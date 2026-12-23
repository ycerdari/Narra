package io.github.ycerdari.narra.pilot;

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
        assertEquals(4, flyway.migrate().migrationsExecuted);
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
}
