package io.github.ycerdari.narra.pilot;

import io.github.ycerdari.narra.domain.*;
import io.github.ycerdari.narra.domain.Workspace.Role;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static io.github.ycerdari.narra.pilot.Database.*;

public final class Pilot {
    private final Database db;
    private final String setupToken;

    public static Pilot local() { return new Pilot(Database.local(), System.getenv("NARRA_SETUP_TOKEN")); }
    Pilot(Database db, String setupToken) {
        this.db = db;
        this.setupToken = setupToken;
    }

    public static final class Expired extends IllegalStateException {
        Expired() { super("Account access changed. Sign in again."); }
    }

    private static String username(String input) {
        String value = input.strip().toLowerCase(Locale.ROOT);
        if (!value.matches("[a-z0-9][a-z0-9._-]{2,47}"))
            throw new IllegalArgumentException("Use 3–48 letters, digits, periods, hyphens or underscores for the username.");
        return value;
    }

    private static long create(Connection c, String user, String password, Role role) throws SQLException {
        byte[] salt = Passwords.salt();
        update(c, "INSERT INTO users(username,salt,password_hash,iterations) VALUES(?,?,?,?)",
                user, salt, Passwords.create(password, salt), Passwords.ROUNDS);
        long id = one(c, "SELECT id FROM users WHERE username=?", r -> r.getLong(1), user);
        update(c, "INSERT INTO user_roles(user_id,role_code) VALUES(?,?)", id, role.name());
        return id;
    }

    public void bootstrap(String user, String password, String token) {
        if (setupToken == null || setupToken.strip().length() < 20 || token == null ||
                !MessageDigest.isEqual(setupToken.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new IllegalArgumentException("Check your one-time setup token.");
        db.transact(c -> {
            one(c, "SELECT role_code FROM roles WHERE role_code='ADMIN' FOR UPDATE", r -> r.getString(1));
            if (!query(c, "SELECT id FROM users LIMIT 1 FOR UPDATE", r -> r.getLong(1)).isEmpty())
                throw new IllegalArgumentException("An account already exists. Sign in instead.");
            long id = create(c, username(user), password, Role.ADMIN);
            audit(c, id, "Created first administrator", null, true);
            return null;
        });
    }

    public Session signIn(String input, String password) {
        String user = username(input);
        var session = db.transact(c -> {
            var found = query(c, """
                    SELECT u.*, ur.role_code, (blocked_until > CURRENT_TIMESTAMP) AS blocked
                    FROM users u JOIN user_roles ur ON ur.user_id=u.id WHERE u.username=? FOR UPDATE
                    """, r -> new Login(r.getLong("id"), r.getLong("revision"), Role.valueOf(r.getString("role_code")),
                    r.getBoolean("enabled"), r.getBoolean("blocked"), r.getBytes("salt"), r.getInt("iterations"),
                    r.getBytes("password_hash")), user);
            Login account = found.isEmpty() ? null : found.getFirst();
            if (account == null) {
                Passwords.matches(password, new byte[16], Passwords.ROUNDS, new byte[32]);
                audit(c, null, "Sign in", null, false);
                return null;
            }
            if (!account.enabled || account.blocked ||
                    !Passwords.matches(password, account.salt, account.rounds, account.hash)) {
                if (account.enabled && !account.blocked)
                    update(c, """
                            UPDATE users SET blocked_until=IF(failed_attempts>=4, CURRENT_TIMESTAMP + INTERVAL 5 MINUTE, NULL),
                            failed_attempts=IF(failed_attempts>=4,0,failed_attempts+1) WHERE id=?
                            """, account.id);
                audit(c, account.id, "Sign in", null, false);
                return null;
            }
            update(c, "UPDATE users SET failed_attempts=0,blocked_until=NULL WHERE id=?", account.id);
            audit(c, account.id, "Sign in", null, true);
            return new LocalSession(account.id, user, account.role, account.version);
        });
        if (session == null) throw new IllegalArgumentException("Sign-in failed. Check your details or wait five minutes after repeated attempts.");
        return session;
    }

    private record Login(long id, long version, Role role, boolean enabled, boolean blocked,
                         byte[] salt, int rounds, byte[] hash) {}

    private final class LocalSession implements Session {
        private final long id;
        private final String user;
        private final Role role;
        private final Directory files;
        private long revision;
        private volatile boolean closed;

        LocalSession(long id, String user, Role role, long revision) {
            this.id = id;
            this.user = user;
            this.role = role;
            this.revision = revision;
            this.files = new Directory(id, role);
        }

        public String username() { return user; }
        public Role role() { return role; }
        public void close() { closed = true; }

        // Authorize before every operation, even when called outside a controller.
        private <T> T run(String action, Role minimum, Work<T> work) {
            if (closed) throw new Expired();
            return db.transact(c -> {
                var current = query(c, """
                        SELECT u.id FROM users u JOIN user_roles ur ON u.id=ur.user_id
                        WHERE u.id=? AND u.enabled=1 AND u.revision=? AND ur.role_code=? FOR UPDATE
                        """, r -> r.getLong(1), id, revision, role.name());
                if (closed || current.isEmpty()) throw new Expired();
                if ((minimum == Role.ADMIN && role != Role.ADMIN) ||
                        (minimum == Role.OFFICER && role == Role.REVIEWER)) {
                    audit(c, id, action, null, false);
                    c.commit();
                    throw new SecurityException("Your account cannot perform this operation.");
                }
                return work.run(c);
            });
        }

        public Workspace load() { return run("Open directory", Role.REVIEWER, files::read); }

        public Change save(Employee original, Draft draft) {
            return run("Save employee", Role.OFFICER, c -> files.save(c, original, draft));
        }

        public Change changeStatus(Employee original, String reason) {
            return run("Change status", Role.ADMIN, c -> files.status(c, original, reason));
        }

        public Workspace loadExamples() {
            return run("Load examples", Role.ADMIN, files::examples);
        }

        public Workspace addOption(boolean department, String value) {
            return run("Manage organization", Role.ADMIN, c -> {
                String name = Draft.required(value, department ? "Department" : "Position", department ? 80 : 100);
                if (name.equalsIgnoreCase(Workspace.ALL)) throw new IllegalArgumentException("Choose another name.");
                update(c, department ? "INSERT INTO departments(name) VALUES(?)" : "INSERT INTO positions(name) VALUES(?)", name);
                audit(c, id, department ? "Added department" : "Added position", null, true);
                return files.read(c);
            });
        }

        public List<String> accountHistory(String input) {
            return run("View account activity", Role.ADMIN, c -> query(c, """
                    SELECT CONCAT(DATE_FORMAT(a.occurred_at,'%Y-%m-%d %H:%i'), '   ·   ',
                                  COALESCE(actor.username,'System'), '   ·   ', a.event_name,
                                  IF(a.outcome='DENIED','   ·   Denied',''))
                    FROM users target JOIN audit_events a ON
                        (a.actor_id=target.id OR a.subject_code=CONCAT('User ',target.id))
                    LEFT JOIN users actor ON actor.id=a.actor_id
                    WHERE target.username=? ORDER BY a.id DESC LIMIT 30
                    """, row -> row.getString(1), input));
        }

        public Workspace createAccount(String input, String password, Role newRole) {
            return run("Create account", Role.ADMIN, c -> {
                long target;
                try {
                    target = create(c, Pilot.username(input), password, newRole);
                } catch (SQLException ex) {
                    if (ex.getErrorCode() != 1062) throw ex;
                    throw new IllegalArgumentException("That username is already taken. Choose another username.", ex);
                }
                audit(c, id, "Created " + newRole, "User " + target, true);
                return files.read(c);
            });
        }

        public Workspace updateAccount(String input, Role newRole, boolean enabled) {
            return run("Change account", Role.ADMIN, c -> {
                long target = one(c, "SELECT id FROM users WHERE username=? FOR UPDATE", r -> r.getLong(1), input);
                if (target == id) throw new IllegalArgumentException("Another administrator must edit your access.");
                update(c, "UPDATE users SET enabled=?,revision=revision+1 WHERE id=?", enabled, target);
                update(c, "UPDATE user_roles SET role_code=? WHERE user_id=?", newRole.name(), target);
                audit(c, id, (enabled ? "Enabled " : "Disabled ") + newRole, "User " + target, true);
                return files.read(c);
            });
        }

        public void changePassword(String current, String replacement) {
            run("Change password", Role.REVIEWER, c -> {
                boolean valid = one(c, "SELECT salt,iterations,password_hash FROM users WHERE id=?",
                        r -> Passwords.matches(current, r.getBytes(1), r.getInt(2), r.getBytes(3)), id);
                if (!valid || Objects.equals(current, replacement))
                    throw new IllegalArgumentException("Check the current passphrase and choose a different one.");
                byte[] salt = Passwords.salt();
                update(c, "UPDATE users SET salt=?,password_hash=?,iterations=?,revision=revision+1 WHERE id=?",
                        salt, Passwords.create(replacement, salt), Passwords.ROUNDS, id);
                audit(c, id, "Changed passphrase", null, true);
                return null;
            });
            revision++;
        }

        public List<DirectoryRow> directory(List<String> codes, Output output) {
            return run("Directory " + output, Role.OFFICER, c -> {
                var rows = query(c, """
                        SELECT e.code,e.full_name,d.name,e.active FROM employees e
                        JOIN departments d ON e.department_id=d.id
                        """, r -> new DirectoryRow(r.getString(1), r.getString(2), r.getString(3),
                        r.getBoolean(4) ? "Active" : "Inactive"));
                var byCode = rows.stream().collect(Collectors.toMap(DirectoryRow::code, Function.identity()));
                var selected = codes.stream().map(byCode::get).toList();
                if (selected.isEmpty() || selected.stream().anyMatch(Objects::isNull))
                    throw new IllegalArgumentException("Refresh the directory and try again.");
                audit(c, id, "Authorized directory " + output, selected.size() + " rows", true);
                return selected;
            });
        }
    }
}
