package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.nio.file.Files;
import java.nio.file.Paths;

public class DBSeeder {

    public static void main(String[] args) {
        // Connect without database name first to create it
        String url = DBConnection.getServerUrl();
        String user = DBConnection.getUser();
        String password = DBConnection.getPassword();

        try (Connection conn = DriverManager.getConnection(url, user, password);
                Statement stmt = conn.createStatement()) {

            System.out.println("Connected to MySQL server.");

            String sqlFile = new String(Files.readAllBytes(Paths.get("sql/database.sql")));
            String[] statements = sqlFile.split(";");

            for (String s : statements) {
                if (!s.trim().isEmpty()) {
                    System.out.println("Executing: " + s.trim().substring(0, Math.min(100, s.trim().length())) + "...");
                    stmt.execute(s.trim());
                }
            }

            System.out.println("Database tables created and seeded successfully!");

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
