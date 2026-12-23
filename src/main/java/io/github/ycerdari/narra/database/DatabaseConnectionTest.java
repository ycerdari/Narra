package io.github.ycerdari.narra.database;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseConnectionTest {

    private DatabaseConnectionTest() {
        // Prevent unnecessary object creation
    }

    public static void main(String[] args) {

        System.out.println("========================================");
        System.out.println("       NARRA BUSINESS APPLICATION");
        System.out.println("       Database Connection Test");
        System.out.println("========================================");

        try {

            // Read database configuration
            String url = getRequiredVariable("NARRA_DB_URL");
            String username = getRequiredVariable("NARRA_DB_USER");
            String password = getRequiredVariable("NARRA_DB_PASSWORD");

            System.out.println("[INFO] Configuration loaded.");
            System.out.println("[INFO] Connecting to MariaDB...");

            // Establish database connection
            try (Connection connection =
                         DriverManager.getConnection(
                                 url,
                                 username,
                                 password
                         )) {

                if (!connection.isValid(5)) {
                    throw new SQLException(
                            "Database connection is invalid."
                    );
                }

                System.out.println("[PASS] Connection established.");

                // Retrieve database driver information
                DatabaseMetaData metadata =
                        connection.getMetaData();

                System.out.println();
                System.out.println("DATABASE INFORMATION");
                System.out.println("----------------------------------------");

                System.out.println(
                        "Database Engine : "
                                + metadata.getDatabaseProductName()
                );

                System.out.println(
                        "Database Version: "
                                + metadata.getDatabaseProductVersion()
                );

                System.out.println(
                        "JDBC Driver     : "
                                + metadata.getDriverName()
                );

                System.out.println(
                        "Driver Version  : "
                                + metadata.getDriverVersion()
                );

                // Verify the connected database and account
                String sql = """
                        SELECT
                            DATABASE() AS database_name,
                            CURRENT_USER() AS database_account,
                            NOW() AS server_time
                        """;

                try (Statement statement =
                             connection.createStatement();

                     ResultSet result =
                             statement.executeQuery(sql)) {

                    if (!result.next()) {
                        throw new SQLException(
                                "Database returned no results."
                        );
                    }

                    String databaseName =
                            result.getString("database_name");

                    String databaseAccount =
                            result.getString("database_account");

                    System.out.println(
                            "Active Database : " + databaseName
                    );

                    System.out.println(
                            "Database Account: " + databaseAccount
                    );

                    System.out.println(
                            "Server Time     : "
                                    + result.getString("server_time")
                    );

                    System.out.println();
                    System.out.println("VERIFICATION");
                    System.out.println("----------------------------------------");

                    if (!"narra_dev".equals(databaseName)) {
                        throw new IllegalStateException(
                                "Incorrect database selected."
                        );
                    }

                    System.out.println(
                            "[PASS] Correct database selected."
                    );

                    if (!"narra_app@localhost".equals(databaseAccount)) {
                        throw new IllegalStateException(
                                "Unexpected database account."
                        );
                    }

                    System.out.println(
                            "[PASS] Correct application account."
                    );

                    System.out.println(
                            "[PASS] SQL query executed successfully."
                    );
                }
            }

            System.out.println(
                    "[PASS] Database connection closed."
            );

            System.out.println();
            System.out.println("========================================");
            System.out.println("      ALL CONNECTION CHECKS PASSED");
            System.out.println("      NARRA DATABASE IS READY");
            System.out.println("========================================");

        } catch (SQLException exception) {

            System.err.println();
            System.err.println("[FAILED] Database connection error.");

            System.err.println(
                    "SQL State  : " + exception.getSQLState()
            );

            System.err.println(
                    "Error Code : " + exception.getErrorCode()
            );

            System.err.println(
                    "Message    : " + exception.getMessage()
            );

            System.exit(1);

        } catch (IllegalStateException exception) {

            System.err.println();
            System.err.println("[FAILED] Configuration error.");
            System.err.println(exception.getMessage());

            System.exit(1);
        }
    }

    private static String getRequiredVariable(String name) {

        String value = System.getenv(name);

        if (value == null || value.isBlank()) {

            throw new IllegalStateException(
                    "Missing environment variable: " + name
            );
        }

        return value;
    }
}