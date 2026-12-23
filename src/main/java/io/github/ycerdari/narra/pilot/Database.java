package io.github.ycerdari.narra.pilot;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Connection settings stay on this laptop. No migrations run from the UI. */
final class Database {
    private final String url;
    private final Properties config = new Properties();

    Database(String url, String user, String password) {
        this.url = url;
        config.setProperty("user", user);
        config.setProperty("password", password);
        config.setProperty("connectTimeout", "4000");
        config.setProperty("socketTimeout", "12000");
    }

    static Database local() {
        String url = required("NARRA_DB_URL");
        if (!url.matches("jdbc:mariadb://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?/narra_dev(\\?.*)?"))
            throw new IllegalArgumentException("Use the local MariaDB URL for narra_dev.");
        return new Database(url, required("NARRA_DB_USER"), required("NARRA_DB_PASSWORD"));
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Set " + key + " and restart Narra.");
        return value;
    }

    interface Work<T> { T run(Connection c) throws SQLException; }
    interface Reader<T> { T read(ResultSet r) throws SQLException; }

    <T> T transact(Work<T> work) {
        return transact(work, 0);
    }

    private <T> T transact(Work<T> work, int retries) {
        try (Connection c = DriverManager.getConnection(url, config)) {
            c.setAutoCommit(false);
            T value;
            try {
                value = work.run(c);
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                // Only retry a known, rolled-back conflict. Never repeat an uncertain commit.
                if (ex instanceof SQLException sql && retries < 3 && (sql.getErrorCode() == 1020
                        || sql.getErrorCode() == 1213 || (sql.getErrorCode() == 1062
                        && sql.getMessage().contains("uq_employee_code")))) {
                    return transact(work, retries + 1);
                }
                throw ex;
            }
            try {
                c.commit();
            } catch (SQLException ex) {
                throw new IllegalStateException("Could not confirm the save. Refresh and check history before retrying.", ex);
            }
            return value;
        } catch (SQLException ex) {
            String message = switch (ex.getErrorCode()) {
                case 1062 -> "That email, name or code is already registered. Check inactive files as well.";
                case 1146, 1054 -> "The pilot schema is missing or outdated. Run the Flyway migrations first.";
                case 1045 -> "MariaDB rejected the application login. Check NARRA_DB_USER and NARRA_DB_PASSWORD.";
                case 1044 -> "The application account cannot access this MariaDB database. Check its database permissions.";
                case 1142, 1143 -> "MariaDB denied this operation. Check the application account's table permissions.";
                case 1020, 1205, 1213 -> "Another update is in progress. Refresh and try again.";
                default -> "Cannot complete the database operation. Check local MariaDB and retry.";
            };
            throw new IllegalStateException(message, ex);
        }
    }

    private static void bind(PreparedStatement s, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
    }

    static int update(Connection c, String sql, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            bind(s, args);
            return s.executeUpdate();
        }
    }

    static <T> List<T> query(Connection c, String sql, Reader<T> mapper, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            bind(s, args);
            var items = new ArrayList<T>();
            try (var rows = s.executeQuery()) {
                while (rows.next()) items.add(mapper.read(rows));
            }
            return items;
        }
    }

    static <T> T one(Connection c, String sql, Reader<T> mapper, Object... args) throws SQLException {
        var items = query(c, sql, mapper, args);
        if (items.size() != 1) throw new IllegalArgumentException("Record unavailable. Refresh and check your selection.");
        return items.getFirst();
    }

    static void audit(Connection c, Long actor, String event, String subject, boolean success) throws SQLException {
        update(c, "INSERT INTO audit_events(actor_id,event_name,subject_code,outcome) VALUES(?,?,?,?)",
                actor, event, subject, success ? "OK" : "DENIED");
    }
}
