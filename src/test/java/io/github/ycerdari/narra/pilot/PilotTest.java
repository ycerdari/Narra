package io.github.ycerdari.narra.pilot;
import static io.github.ycerdari.narra.domain.Payroll.Action.*;
import static io.github.ycerdari.narra.domain.Attendance.*;
import io.github.ycerdari.narra.domain.*;

import io.github.ycerdari.narra.domain.Draft;
import io.github.ycerdari.narra.domain.Workspace.Role;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="narra.integration", matches="true")
class PilotTest {
    private static Draft hire(String name, String email) {
        return new Draft(name, "HR Specialist", "People", email, "Test Relative", "Sibling",
                "0917 000 0000", "", "Single", "Regular", LocalDate.of(2025,1,2));
    }

    // Only called on the disposable, initially empty narra_test schema below.
    private void seedAccounts(Database db) {
        if (!Boolean.getBoolean("narra.largeDirectory")) return;
        db.transact(c -> {
            Database.update(c, """
                    INSERT INTO users(username, salt, password_hash, iterations, enabled)
                    SELECT CONCAT('trial.', LPAD(seq, 4, '0')), RANDOM_BYTES(16), RANDOM_BYTES(32),
                           600000, MOD(seq, 4) <> 0 FROM seq_1_to_998
                    """);
            return Database.update(c, """
                    INSERT INTO user_roles(user_id, role_code)
                    SELECT id, IF(MOD(id, 3)=0,'OFFICER','REVIEWER') FROM users WHERE username LIKE 'trial.%'
                    """);
        });
    }

    @Test void localPilot() throws Exception {
        var url = System.getenv("NARRA_TEST_URL");
        var user = System.getenv("NARRA_TEST_USER");
        var password = System.getenv("NARRA_TEST_PASSWORD");
        assertTrue(url != null && url.matches("jdbc:mariadb://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?/narra_test"),
                "Use a fresh local narra_test schema");
        try (var c = DriverManager.getConnection(url, user, password); var stmt = c.createStatement();
             var r = stmt.executeQuery("SHOW TABLES")) {
            assertFalse(r.next(), "Tests require a new empty schema. No tables were removed.");
        }
        var flyway = Flyway.configure().dataSource(url, user, password).load();
        var oldSchema=Flyway.configure().dataSource(url,user,password).target("4").load();
        assertEquals(4,oldSchema.migrate().migrationsExecuted);
        try(var connection=DriverManager.getConnection(url,user,password);var sql=connection.createStatement()){
            sql.execute("INSERT INTO users(username,salt,password_hash,iterations,enabled) VALUES('migrationcheck',RANDOM_BYTES(16),RANDOM_BYTES(32),600000,0)");
            sql.execute("INSERT INTO employees(code,full_name,department_id,position_id,created_by,updated_by) VALUES('VERIFY','Test Person',1,1,1,1)");
            sql.execute("INSERT INTO emergency_contacts VALUES(1,'Test Contact','Sibling','09170000000')");
            sql.execute("INSERT INTO employment_history(employee_id,actor_id,description,effective_date,department_id,position_id) VALUES(1,1,'Imported',CURRENT_DATE,1,1)");
            assertEquals(3,flyway.migrate().migrationsExecuted);
            try(var result=sql.executeQuery("SELECT full_name,contact_name,assignment_label FROM employees e JOIN emergency_contacts x ON x.employee_id=e.id JOIN employment_history h ON h.employee_id=e.id WHERE code='VERIFY'")){
                assertTrue(result.next());
                assertEquals("Test Person",result.getString(1));
                assertEquals("Test Contact",result.getString(2));
                assertEquals("Design / Product Designer",result.getString(3));
            }
            sql.execute("DELETE FROM employment_history WHERE employee_id=1");
            sql.execute("DELETE FROM emergency_contacts WHERE employee_id=1");
            sql.execute("DELETE FROM employees WHERE code='VERIFY'");
            sql.execute("DELETE FROM users WHERE username='migrationcheck'");
        }
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted);
        var db = new Database(url, user, password);
        // Optionally exercise the same non-DELETE grants used by the Windows pilot.
        var appUser = System.getenv("NARRA_TEST_APP_USER");
        var appPassword = System.getenv("NARRA_TEST_APP_PASSWORD");
        assertEquals(appUser == null, appPassword == null, "Provide both test application credentials or neither");
        var appDb = appUser == null ? db : new Database(url, appUser, appPassword);
        String token = UUID.randomUUID().toString();
        String pass = UUID.randomUUID().toString();
        var pilot = new Pilot(appDb, token);
        assertThrows(IllegalArgumentException.class, () -> pilot.bootstrap("user1", pass, "invalid"));
        boolean ui = Boolean.getBoolean("narra.uiTests");
        if (ui) new io.github.ycerdari.narra.shell.ShellSmokeTest().exercise(pilot, pass, token, () -> seedAccounts(db));
        else pilot.bootstrap("owner", pass, token);
        assertThrows(IllegalArgumentException.class, () -> pilot.bootstrap("user1", pass, token));
        assertThrows(IllegalArgumentException.class, () -> pilot.signIn("owner", "invalid"));
        try (var owner = pilot.signIn("owner", pass)) {
            if (ui) {
                var updatedContact = owner.load().get("0023");
                assertEquals("Ana Santos", updatedContact.contact());
                var clear = new Draft(updatedContact.name(), updatedContact.role(), updatedContact.department(),
                        updatedContact.email(), "", "", "", "", "", "Regular", updatedContact.start());
                if (appUser != null) {
                    var denied = assertThrows(IllegalStateException.class, () -> owner.save(updatedContact, clear));
                    assertTrue(denied.getMessage().contains("cannot remove an emergency contact"));
                    assertEquals(updatedContact, owner.load().get("0023"));
                }
                // Restore the starting fixture and exercise an authorized removal.
                try (var fixtureOwner = new Pilot(db, null).signIn("owner", pass)) {
                    fixtureOwner.save(updatedContact, clear);
                }
            } else owner.loadExamples();
            var examples = owner.load();
            assertEquals(8, examples.people().size());
            assertEquals("0031", examples.nextCode());
            var noContact = examples.get("0023");
            assertTrue(noContact.contact().isEmpty());
            assertTrue(owner.save(noContact, noContact.draft()).saved().contact().isEmpty());
            assertEquals(3, owner.load().tasks().size());
            assertThrows(IllegalArgumentException.class, owner::loadExamples);
            owner.createAccount("editor", pass, Role.OFFICER);
            if (!ui) owner.createAccount("reader", pass, Role.REVIEWER);
            owner.addOption(true, "Training");
            owner.addOption(false, "Trainer");
            var editor = pilot.signIn("editor", pass);
            var reader = pilot.signIn("reader", pass);
            assertThrows(SecurityException.class, () -> reader.accountHistory("owner"));
            assertThrows(SecurityException.class, () -> editor.accountHistory("reader"));
            assertTrue(owner.accountHistory("reader").stream().anyMatch(line -> line.contains("Created Read-only reviewer")));
            var before = editor.load().get("0023");
            assertTrue(reader.load().get("0024").phone().isBlank());
            assertTrue(reader.load().history().isEmpty());
            assertThrows(SecurityException.class, () -> reader.directory(List.of("0023"), Session.Output.CSV));
            assertThrows(SecurityException.class, () -> reader.save(null, hire("Example", "")));
            assertThrows(SecurityException.class, () -> editor.changeStatus(before, "Test"));
            assertThrows(SecurityException.class, () -> editor.createAccount("user2", pass, Role.ADMIN));
            var change = editor.save(before, new Draft(before.name(), before.role(), before.department(), before.email(),
                    "Example Contact", "Sister", "0917 000 0023", "", "", "Regular", before.start()));
            assertEquals(2, change.workspace().tasks().size());
            assertEquals("0031", change.workspace().nextCode());
            assertThrows(IllegalArgumentException.class, () -> editor.save(before, before.draft()));
            var renewed = new Pilot(appDb, null).signIn("editor", pass);
            assertEquals("Example Contact", renewed.load().get("0023").contact());
            assertFalse(owner.load().audit().toString().contains("Example Contact"));
            assertFalse(owner.load().history().toString().contains("0917"));
            var archived = owner.changeStatus(change.saved(), "Pilot test").saved();
            assertFalse(archived.active());
            assertNotNull(archived.inactiveDate());
            assertEquals(7, reader.load().people().size());
            assertEquals("0023", owner.changeStatus(archived, "Return").saved().code());

            assertThrows(IllegalArgumentException.class, () -> editor.save(null, hire("Duplicate", before.email())));
            db.transact(c -> Database.update(c, "CREATE TRIGGER test_interrupt BEFORE INSERT ON employment_history "
                    + "FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Simulated interruption'"));
            assertThrows(IllegalStateException.class, () -> editor.save(null, hire("Interrupted", "interrupt@example.com")));
            db.transact(c -> Database.update(c, "DROP TRIGGER test_interrupt"));
            assertEquals(8, editor.load().people().size());
            assertEquals("0031", editor.load().nextCode());
            try (var pool = Executors.newFixedThreadPool(2)) {
                var first = pool.submit(() -> editor.save(null, hire("One", "one@example.com")).saved());
                var second = pool.submit(() -> owner.save(null, hire("Two", "two@example.com")).saved());
                assertNotEquals(first.get(20, TimeUnit.SECONDS).code(), second.get(20, TimeUnit.SECONDS).code());
            }
            assertEquals("0033", owner.load().nextCode());
            db.transact(c -> Database.update(c, "UPDATE id_counters SET last_code='0031' WHERE series='employee'"));
            assertEquals("0033", editor.save(null, hire("Three", "three@example.com")).saved().code());
            var rows = editor.directory(List.of("0033", "0023"), Session.Output.PDF);
            assertEquals("Three", rows.getFirst().name());
            assertEquals("Mara Santos", rows.getLast().name());
            var person=owner.load().get("0025");
            var alt=Entry.fresh("0025",Entry.Kind.Contact).revise(List.of("Test","Sibling","09170000000"),null,false);
            assertThrows(SecurityException.class,()->reader.store(person,alt,null,null));
            var personal=Entry.fresh("0024",Entry.Kind.Personal).revise(List.of("Luis","","Reyes","","Lou","1999-02-28","Filipino",""),null,false);
            owner.store(owner.load().get("0024"),personal,null,null);
            assertEquals("Lou",editor.load().entries().getFirst().field(4));
            var extended=editor.store(person,alt,null,null);
            assertThrows(IllegalStateException.class,()->owner.store(person,alt,null,null));
            assertTrue(reader.load().entries().isEmpty());
            assertEquals(2,extended.entries().size());
            var career=Entry.fresh("0026",Entry.Kind.Employment).revise(List.of("Demo","Trainer","2024-01-01","2024-05-31"),null,false);
            var a=editor.store(editor.load().get("0026"),career,null,null);
            var education=Entry.fresh("0026",Entry.Kind.Education).revise(List.of("Certificate","Demo","2020"),null,false);
            var b=editor.store(a.get("0026"),education,null,null);
            var address=Entry.fresh("0026",Entry.Kind.Addresses).revise(List.of("Test building",""),null,false);
            var d=editor.store(b.get("0026"),address,null,null);
            assertEquals(3,d.entries().stream().filter(e->e.code().equals("0026")).count());
            assertThrows(IllegalArgumentException.class,()->editor.store(d.get("0026"),
                career.revise(List.of("Demo","Trainer","2024-01-01","2023-12-31"),null,false),null,null));
            assertThrows(IllegalArgumentException.class,()->owner.organize(false,"Product Designer","Product Designer","",false));
            assertThrows(SecurityException.class,()->editor.pay("0025",pass));
            assertThrows(SecurityException.class,()->owner.pay("0025","bad"));
            owner.organize(false,"Trainer","Tutor","Training",true);
            assertTrue(owner.load().positions().contains("Tutor"));
            if(System.getenv("NARRA_FILE_KEY")!=null){
                var privateData=owner.pay("0025",pass).revise(List.of("34567.89","Monthly","","","",""),null,false);
                var w=owner.store(extended.get("0025"),privateData,null,pass);
                assertFalse(w.toString().contains("34567.89"));
                assertEquals("34567.89",owner.pay("0025",pass).field(0));
                var doc=Entry.fresh("0025",Entry.Kind.Document).revise(List.of("Contract","Legal","Pending","PDF"),LocalDate.now(),false);
                byte[] bytes="fictional test".getBytes();
                var due=editor.store(w.get("0025"),doc,bytes,null);
                assertTrue(due.tasks().stream().anyMatch(t->t.issue()==Workspace.Issue.EXPIRY));
                var file=due.entries().stream().filter(e->e.kind()==Entry.Kind.Document).findFirst().orElseThrow();
                assertThrows(SecurityException.class,()->reader.document(file));
                assertArrayEquals(bytes,owner.document(file));
                var archivedFile=editor.store(due.get("0025"),file.revise(file.fields(),file.expires(),true),null,null);
                assertFalse(archivedFile.tasks().stream().anyMatch(t->t.issue()==Workspace.Issue.EXPIRY));
                assertArrayEquals(bytes,owner.document(file));
            }
            db.transact(c -> Database.update(c, "UPDATE employment_history SET occurred_at='2025-01-15 08:01:02.028' ORDER BY id LIMIT 1"));
            verifyAttendance(pilot,owner,editor,reader,pass);
            owner.updateAccount("reader", Role.OFFICER, false);
            assertThrows(Pilot.Expired.class, reader::load);
            assertThrows(IllegalArgumentException.class, () -> pilot.signIn("reader", pass));
            String updated = UUID.randomUUID().toString();
            editor.changePassword(pass, updated);
            assertThrows(Pilot.Expired.class, renewed::load);
            assertEquals(11, pilot.signIn("editor", updated).load().people().size());
            editor.close();
            assertThrows(Pilot.Expired.class, editor::load);
        }
    }

    private void verifyAttendance(Pilot currentPilot,Session owner,Session editor,Session reader,String pass)throws Exception{
        var d=today().minusDays(8);
        assertThrows(SecurityException.class,reader::attendance);
        assertThrows(SecurityException.class,()->editor.setPin("0023","123456"));
        owner.exitClock(pass);
        owner.setPin("0023","123456");
        assertThrows(SecurityException.class,()->owner.punch("0023","wrong",0));
        long start=owner.attendance().revision;
        owner.post(start,List.of(event(Type.ASSIGN,"0023",today(),"Regular"),event(Type.ASSIGN,"0024",d,"Night")));
        assertThrows(IllegalArgumentException.class,()->owner.post(start,List.of(event(Type.ASSIGN,"0025",d,"Morning"))));
        assertTrue(owner.punch("0023","123456",0).contains("Clocked in"));
        assertThrows(IllegalArgumentException.class,()->owner.punch("0023","123456",0));
        assertThrows(IllegalArgumentException.class,()->owner.post(owner.attendance().revision,List.of(event(Type.ASSIGN,"0024",d.plusDays(1),"Morning"))));
        editor.post(editor.attendance().revision,List.of(event(Type.ENTRY,"0024",d,"22:00","02:00","03:00","","Missing out")));
        owner.post(owner.attendance().revision,List.of(event(Type.CORRECTION,"0024",d,"22:00","02:00","03:00","08:00","Forgot")));
        var id=owner.attendance().pending.keySet().iterator().next();
        var decision=event(Type.APPROVE,"0024",d,id.toString(),"");
        assertThrows(IllegalArgumentException.class,()->owner.post(owner.attendance().revision,List.of(decision)));
        owner.createAccount("approver",pass,Role.ADMIN);
        try(var approver=currentPilot.signIn("approver",pass)){
            approver.post(approver.attendance().revision,List.of(decision));
            editor.post(editor.attendance().revision,List.of(event(Type.OVERTIME,"0024",d,"Delivery")));
            id=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.APPROVE,"0024",d,id.toString(),"Reviewed")));
            assertEquals(60,owner.attendance().day("0024",d).approved());
            owner.post(owner.attendance().revision,List.of(event(Type.CLOSE,"",d,d.toString())));
            assertThrows(IllegalArgumentException.class,()->owner.post(owner.attendance().revision,List.of(event(Type.HOLIDAY,"",d,"Closed"))));
            owner.post(owner.attendance().revision,List.of(event(Type.EXPORT,"",d,"Payroll summary","CSV","Authorized")));
            var exported=owner.attendance().events.getLast();
            owner.post(owner.attendance().revision,List.of(event(Type.REOPEN,"",d,"Check shift")));
            id=owner.attendance().pending.keySet().iterator().next();
            approver.post(approver.attendance().revision,List.of(event(Type.APPROVE,"",d,id.toString(),"OK")));
            assertFalse(owner.attendance().locked(d));
            assertTrue(owner.attendance().superseded(exported));
            editor.post(editor.attendance().revision,List.of(event(Type.CORRECTION,"0024",d,"22:00","02:00","03:00","08:15","Updated")));
            id=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.APPROVE,"0024",d,id.toString(),"Reviewed")));
            editor.post(editor.attendance().revision,List.of(event(Type.OVERTIME,"0024",d,"Late delivery")));
            id=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.REJECT,"0024",d,id.toString(),"Unconfirmed")));
            assertEquals(0,owner.attendance().day("0024",d).approved());
            var l=d.minusDays(2);
            owner.post(owner.attendance().revision,List.of(event(Type.ASSIGN,"0025",l,"Regular"),
                event(Type.CREDIT,"0025",l,"Vacation","1","Annual")));
            var request=event(Type.LEAVE,"0025",l,"Vacation","Travel");
            editor.post(editor.attendance().revision,List.of(request));
            assertThrows(IllegalArgumentException.class,()->editor.post(editor.attendance().revision,List.of(request)));
            var ref=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.APPROVE,"0025",l,""+ref,"OK")));
            assertEquals(0,owner.attendance().balance("0025",l.getYear(),"Vacation"));
            assertEquals("Vacation leave",owner.attendance().day("0025",l).status());
            assertThrows(IllegalArgumentException.class,()->editor.post(editor.attendance().revision,List.of(event(Type.ENTRY,"0025",l,"08:00","","","17:00","Test"))));
            editor.post(editor.attendance().revision,List.of(event(Type.CANCEL_LEAVE,"0025",l,"Vacation","Changed")));
            ref=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.APPROVE,"0025",l,""+ref,"OK")));
            assertEquals(1,owner.attendance().balance("0025",l.getYear(),"Vacation"));
            editor.post(editor.attendance().revision,List.of(request));
            ref=owner.attendance().pending.keySet().iterator().next();
            owner.post(owner.attendance().revision,List.of(event(Type.APPROVE,"0025",l,""+ref,"OK"),event(Type.CLOSE,"",l,l.toString())));
            long closing=owner.attendance().closed.get(l).id();
            var fields=List.of("160","1.25","100","20","10","30","40","0");
            assertThrows(SecurityException.class,()->editor.payroll(PREPARE,closing,"0025",0,fields,pass));
            if(System.getenv("NARRA_FILE_KEY")!=null){
                var draft=owner.payroll(PREPARE,closing,"0025",0,fields,pass);
                assertEquals("1728.39",draft.values().getLast());
                assertThrows(IllegalArgumentException.class,()->owner.payroll(APPROVE,closing,"0025",draft.id(),List.of("OK"),pass));
                assertThrows(IllegalArgumentException.class,()->owner.payroll(EXPORT,closing,"0025",draft.id(),List.of(),pass));
                assertEquals("Approved",approver.payroll(APPROVE,closing,"0025",draft.id(),List.of("OK"),pass).status());
                assertEquals(draft.values(),owner.payroll(EXPORT,closing,"0025",draft.id(),List.of(),pass).values());
                assertThrows(IllegalArgumentException.class,()->owner.payroll(PREPARE,closing,"0025",0,fields,pass));
            }
            owner.post(owner.attendance().revision,List.of(event(Type.CLOSE,"",d,d.toString())));
        }
        if(System.getenv("NARRA_FILE_KEY")!=null){
            var path=java.nio.file.Files.createTempDirectory("attendance").resolve("test.narra");
            owner.snapshot(path,false);owner.snapshot(path,true);
            var archive=path.resolveSibling("full.narra7");
            assertThrows(SecurityException.class,()->editor.backup(archive,null,true,pass));
            owner.backup(archive,null,true,pass);
            owner.backup(archive,null,false,pass);
            var sql=path.resolveSibling("restored.sql");
            owner.backup(archive,sql,false,pass);
            assertTrue(java.nio.file.Files.readString(sql).contains("CREATE TABLE `payroll_slips`"));
            assertTrue(java.nio.file.Files.readString(sql).contains("2025-01-15 08:01:02.028000"));
            if(System.getenv("NARRA_TEST_RECOVERY")!=null)
                java.nio.file.Files.copy(sql,java.nio.file.Path.of(System.getenv("NARRA_TEST_RECOVERY")));
            var corrupted=java.nio.file.Files.readAllBytes(archive);
            corrupted[30]^=1;
            java.nio.file.Files.write(archive,corrupted);
            assertThrows(IllegalStateException.class,()->owner.backup(archive,null,false,pass));
            java.nio.file.Files.delete(archive);java.nio.file.Files.delete(sql);
            java.nio.file.Files.delete(path);java.nio.file.Files.delete(path.getParent());
        }
    }
}
