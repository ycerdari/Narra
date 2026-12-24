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
        public void backup(java.nio.file.Path archive,java.nio.file.Path output,boolean create,String pass){
            run("Backup",Role.ADMIN,c->{
                authenticate(c,pass);
                if(create)Recovery.create(c,archive);
                else Recovery.recover(archive,output);
                audit(c,id,create?"Database backup":output==null?"Verify archive":"Recover SQL",null,true);
                return null;
            });
        }
        public void snapshot(java.nio.file.Path path,boolean verify){
            run("Attendance recovery",Role.ADMIN,c->{
                var book=ledger(c,-1);
                AttendanceSnapshot.process(path,verify,book.state);
                book.append(Attendance.event(verify?Attendance.Type.VERIFY:Attendance.Type.BACKUP,"",Attendance.today(),"Revision "+book.state.revision));
                return null;
            });
        }
        private TimeLedger ledger(Connection c,long revision)throws SQLException{
            return new TimeLedger(c,id,user,role==Role.ADMIN,revision);
        }
        public Attendance attendance(){
            return run("Read attendance",Role.OFFICER,c->ledger(c,-1).state);
        }
        public void post(long expected,List<Attendance.Event> batch){
            run("Change attendance",Role.OFFICER,c->{
                Attendance.require(expected>=0&&!batch.isEmpty(),"Select records first.");
                var book=ledger(c,expected);
                for(var e:batch) book.change(e);
                audit(c,id,"Attendance "+batch.getFirst().type(),batch.size()+" events",true);
                return null;
            });
        }
        public void setPin(String code,String pin){
            run("Set kiosk PIN",Role.ADMIN,c->{ledger(c,-1).pin(code,pin);return null;});
        }
        public String punch(String code,String pin,int index){
            return run("Kiosk",Role.ADMIN,c->ledger(c,-1).punch(code,pin,index,java.time.LocalDateTime.now(Attendance.MANILA)));
        }
        public void exitClock(String pass){
            run("Exit kiosk",Role.ADMIN,c->{authenticate(c,pass);return null;});
        }
        private void authenticate(Connection c,String pass) throws SQLException {
            if(pass==null || !one(c,"SELECT salt,iterations,password_hash,COALESCE(blocked_until>CURRENT_TIMESTAMP,0) FROM users WHERE id=?",
                    r->!r.getBoolean(4)&&Passwords.matches(pass,r.getBytes(1),r.getInt(2),r.getBytes(3)),id)){
                update(c,"""
                    UPDATE users SET blocked_until=IF(failed_attempts>=4,CURRENT_TIMESTAMP+INTERVAL 5 MINUTE,NULL),
                    failed_attempts=IF(failed_attempts>=4,0,failed_attempts+1)
                    WHERE id=? AND (blocked_until IS NULL OR blocked_until<=CURRENT_TIMESTAMP)
                    """,id);
                audit(c,id,"Pay access",null,false);
                c.commit();
                throw new SecurityException("Check your passphrase or wait five minutes after repeated attempts.");
            }
            update(c,"UPDATE users SET failed_attempts=0,blocked_until=NULL WHERE id=?",id);
        }

        private long touch(Connection c,Employee p) throws SQLException {
            if(update(c,"UPDATE employees SET revision=revision+1,updated_by=? WHERE code=? AND active=1 AND revision=?",
                    id,p.code(),p.version())!=1) throw new IllegalStateException("Employee changed or inactive. Refresh before editing.");
            return one(c,"SELECT id FROM employees WHERE code=?",r->r.getLong(1),p.code());
        }

        public Workspace photo(Employee p,byte[] png){
            return run("Change portrait",Role.OFFICER,c->{
                if(png!=null && png.length>400000) throw new IllegalArgumentException("Crop a smaller image.");
                update(c,"UPDATE employees SET portrait_png=?, sample_portrait=NULL WHERE id=?",png,touch(c,p));
                files.record(c,p.code(),png==null?"Photo removed":"Photo updated",null);
                return files.read(c);
            });
        }

        private static String context(String code,Entry.Kind kind,String slot,int version){
            return code+"/"+kind+"/"+slot+"/"+version;
        }

        public Workspace store(Employee p,Entry e,byte[] attachment,String pass){
            boolean pay=e.kind()==Entry.Kind.Pay;
            return run("Update "+e.kind(),pay?Role.ADMIN:Role.OFFICER,c->{
                if(pay) authenticate(c,pass);
                e.validate();
                if(!p.code().equals(e.code()) || !(e.kind().many?java.util.UUID.fromString(e.slot()).toString():"primary").equals(e.slot())
                        || e.archived()&&(!e.kind().many||e.edition()==0))
                    throw new IllegalArgumentException("Invalid record selection.");
                long employee=touch(c,p);
                if(e.kind()==Entry.Kind.Personal){
                    var name=String.join(" ",e.fields().subList(0,4)).trim().replaceAll(" +"," ");
                    update(c,"UPDATE employees SET full_name=? WHERE id=?",Draft.required(name,"Full name",120),employee);
                }
                int last=one(c,"SELECT COALESCE(MAX(edition),0) FROM file_entries WHERE employee_id=? AND kind=? AND slot=?",
                        r->r.getInt(1),employee,e.kind().name(),e.slot());
                if(last!=e.edition()) throw new IllegalStateException("This record changed. Refresh and try again.");
                String summary=String.join("\t",e.fields());
                byte[] data=null;
                if(pay) {
                    data=summary.getBytes(StandardCharsets.UTF_8);
                    summary="";
                } else if(e.kind()==Entry.Kind.Document&&!e.archived()){
                    if(attachment==null||attachment.length==0||attachment.length>5000000)
                        throw new IllegalArgumentException("Choose a document up to 5 MB.");
                    data=attachment;
                }
                if(data!=null){
                    // Reject a replacement Windows profile key before writing mixed-key records.
                    byte[] marker=one(c,"SELECT marker FROM file_key_check WHERE id=1 FOR UPDATE",r->r.getBytes(1));
                    if(marker==null) update(c,"UPDATE file_key_check SET marker=? WHERE id=1",
                            Vault.transform(true,"Narra file key",new byte[]{1}));
                    else Vault.transform(false,"Narra file key",marker);
                    data=Vault.transform(true,context(e.code(),e.kind(),e.slot(),last+1),data);
                }
                update(c,"INSERT INTO file_entries(employee_id,kind,slot,edition,summary,expires,archived,payload,author) VALUES(?,?,?,?,?,?,?,?,?)",
                        employee,e.kind().name(),e.slot(),last+1,summary,e.expires(),e.archived(),data,id);
                files.record(c,e.code(),e.kind()+(e.archived()?" archived":last==0?" added":" updated"),"Version "+(last+1));
                return files.read(c);
            });
        }

        public Payroll.Slip payroll(Payroll.Action action,long closing,String code,long slip,List<String> inputs,String pass){
            return run("Payroll",Role.ADMIN,c->{
                authenticate(c,pass);
                var book=ledger(c,-1).state;
                var period=book.closed.values().stream().filter(e->e.id()==closing).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Refresh and select a closed period."));
                String context="Narra payroll/"+closing+"/"+code;
                String sql="""
                    SELECT p.id,p.status,u.username,COALESCE(r.username,''),COALESCE(p.review_note,''),p.payload
                    FROM payroll_slips p JOIN users u ON p.prepared_by=u.id LEFT JOIN users r ON p.reviewed_by=r.id
                    WHERE p.closing=? AND p.employee_code=? ORDER BY p.id DESC LIMIT 1
                    """;
                var last=query(c,sql,r->new Payroll.Slip(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),
                    List.of(new String(Vault.transform(false,context,r.getBytes(6)),StandardCharsets.UTF_8).split("\t",-1))),closing,code);
                Payroll.Slip result=last.isEmpty()?null:last.getFirst();
                if(action==Payroll.Action.PREPARE){
                    Attendance.require(result==null||result.status().equals("Rejected"),"Open the existing payslip for this period.");
                    var pay=query(c,"""
                        SELECT e.full_name,f.edition,f.payload FROM employees e JOIN file_entries f ON e.id=f.employee_id
                        WHERE e.code=? AND f.kind='Pay' ORDER BY f.edition DESC LIMIT 1
                        """,r->Payroll.calculate(book,period,code,r.getString(1),
                            new String(Vault.transform(false,context(code,Entry.Kind.Pay,"primary",r.getInt(2)),r.getBytes(3)),
                                StandardCharsets.UTF_8).split("\t",-1)[0],inputs),code);
                    Attendance.require(!pay.isEmpty(),"Save the monthly salary in Pay & IDs first.");
                    byte[] payload=Vault.transform(true,context,String.join("\t",pay.getFirst()).getBytes(StandardCharsets.UTF_8));
                    update(c,"INSERT INTO payroll_slips(closing,employee_code,prepared_by,payload) VALUES(?,?,?,?)",closing,code,id,payload);
                    result=new Payroll.Slip(one(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)),"Draft",user,"","",pay.getFirst());
                }else{
                    Attendance.require(result!=null,"Prepare a draft first.");
                    if(action!=Payroll.Action.VIEW)Attendance.require(result.id()==slip,"Reload the current payslip.");
                    if(action==Payroll.Action.EXPORT)Attendance.require(result.status().equals("Approved"),"Approval required.");
                    if(action==Payroll.Action.APPROVE||action==Payroll.Action.REJECT){
                        Attendance.require(result.status().equals("Draft")&&!result.maker().equals(user),"Another administrator must review an open draft.");
                        String note=inputs.getFirst().strip();
                        Attendance.require(note.length()<=240&&(action!=Payroll.Action.REJECT||!note.isEmpty()),"Give a rejection reason, maximum 240 characters.");
                        String status=action==Payroll.Action.APPROVE?"Approved":"Rejected";
                        update(c,"UPDATE payroll_slips SET status=?,reviewed_by=?,review_note=?,reviewed_at=CURRENT_TIMESTAMP WHERE id=?",status,id,note,slip);
                        result=new Payroll.Slip(slip,status,result.maker(),user,note,result.values());
                    }
                }
                audit(c,id,"Payroll "+action+" #"+result.id(),code,true);
                return result;
            });
        }

        public Entry pay(String code,String pass){
            return run("Read pay",Role.ADMIN,c->{
                authenticate(c,pass);
                var rows=query(c,"SELECT f.edition,f.payload FROM file_entries f JOIN employees e ON f.employee_id=e.id WHERE e.code=? AND f.kind='Pay' ORDER BY f.edition DESC LIMIT 1",
                    r->new Entry(code,Entry.Kind.Pay,"primary",r.getInt(1),List.of(new String(Vault.transform(false,
                        context(code,Entry.Kind.Pay,"primary",r.getInt(1)),r.getBytes(2)),StandardCharsets.UTF_8).split("\t",-1)),null,false,""),code);
                files.record(c,code,"Pay access authorized",null);
                return rows.isEmpty()?Entry.fresh(code,Entry.Kind.Pay):rows.getFirst();
            });
        }

        public byte[] document(Entry e){
            return run("Open document",Role.OFFICER,c->{
                var bytes=one(c,"SELECT f.payload FROM file_entries f JOIN employees p ON p.id=f.employee_id WHERE p.code=? AND f.kind='Document' AND f.slot=? AND f.edition=? AND f.archived=0",
                        r->r.getBytes(1),e.code(),e.slot(),e.edition());
                files.record(c,e.code(),"Document viewed","Version "+e.edition());
                return Vault.transform(false,context(e.code(),Entry.Kind.Document,e.slot(),e.edition()),bytes);
            });
        }

        public Workspace organize(boolean department,String old,String input,String unit,boolean enabled){
            return run("Edit organization",Role.ADMIN,c->{
                String name=Draft.required(input,"Name",department?80:100);
                if(name.equalsIgnoreCase(Workspace.ALL)) throw new IllegalArgumentException("Choose another name.");
                if(department){
                    one(c,"SELECT id FROM departments WHERE name=? FOR UPDATE",r->r.getLong(1),old);
                    update(c,"UPDATE departments SET name=? WHERE name=?",name,old);
                } else {
                    long job=one(c,"SELECT id FROM positions WHERE name=? FOR UPDATE",r->r.getLong(1),old);
                    Long dept=unit.isEmpty()?null:one(c,"SELECT id FROM departments WHERE name=?",r->r.getLong(1),unit);
                    if(!query(c,"SELECT id FROM employees WHERE position_id=? AND (?=0 OR department_id<>?) FOR UPDATE",
                            r->r.getLong(1),job,enabled,dept).isEmpty())
                        throw new IllegalArgumentException("Reassign affected employees first.");
                    update(c,"UPDATE positions SET name=?,department_id=?,enabled=? WHERE id=?",name,dept,enabled,job);
                }
                audit(c,id,department?"Updated department":"Updated position",null,true);
                return files.read(c);
            });
        }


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
