import org.flywaydb.core.Flyway;
import java.sql.DriverManager;

/** Only for an empty, disposable MariaDB fixture. Dump and restore between invocations. */
public class UpgradeCheck {
    public static void main(String[] args) throws Exception {
        String url = System.getenv("NARRA_TEST_URL");
        if (url == null || !url.matches("jdbc:mariadb://127[.]0[.]0[.]1:[0-9]+/narra_test"))
            throw new IllegalArgumentException("Expected loopback narra_test");
        boolean prepare = switch (args[0]) {
            case "prepare" -> true;
            case "upgrade" -> false;
            default -> throw new IllegalArgumentException("Expected prepare or upgrade");
        };
        String user = System.getenv("NARRA_TEST_USER"), password = System.getenv("NARRA_TEST_PASSWORD");
        var flyway = Flyway.configure().dataSource(url,user,password).cleanDisabled(true)
                .target(prepare ? "6" : "7").load();
        try (var connection = DriverManager.getConnection(url,user,password);
             var sql = connection.createStatement()) {
            if (prepare && sql.executeQuery("SHOW TABLES").next()) throw new IllegalStateException("Expected empty schema");
            if (!prepare && !"6".equals(flyway.info().current().getVersion().toString()))
                throw new IllegalStateException("Expected V6");
            if (flyway.migrate().migrationsExecuted != (prepare ? 6 : 1)) throw new AssertionError("Migration count");
            if (prepare) {
                sql.executeUpdate("INSERT INTO users(username,salt,password_hash,iterations,enabled) VALUES ('qa',RANDOM_BYTES(16),RANDOM_BYTES(32),600000,false)");
                sql.executeUpdate("INSERT INTO employees(code,full_name,department_id,created_by,updated_by) VALUES ('QA01','QA Sample',1,1,1)");
            } else {
                flyway.validate();
                if (flyway.migrate().migrationsExecuted != 0) throw new AssertionError("Unexpected repeat");
                sql.executeQuery("SELECT id FROM payroll_slips LIMIT 1").close();
                if (!sql.executeQuery("SELECT id FROM employees WHERE code='QA01' AND full_name='QA Sample'").next())
                    throw new AssertionError("Missing employee");
            }
            System.out.println(args[0] + " passed");
        }
    }
}
