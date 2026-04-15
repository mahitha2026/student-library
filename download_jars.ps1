package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/library_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "Aj@8328124133";

    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(getUrl(), getUser(), getPassword());
        } catch (ClassNotFoundException e) {
            System.err.println("JDBC Driver not found!");
            e.printStackTrace();
            throw new SQLException("Database driver missing.", e);
        } catch (SQLException e) {
            throw new SQLException(
                    "Unable to connect to MySQL. Check that the MySQL server is running, the 'library_db' database exists, and the credentials are correct. "
                            + "You can override them with DB_URL, DB_USER, and DB_PASSWORD environment variables.",
                    e);
        }
    }

    public static String getUrl() {
        return readSetting("DB_URL", DEFAULT_URL);
    }

    public static String getUser() {
        return readSetting("DB_USER", DEFAULT_USER);
    }

    public static String getPassword() {
        return readSetting("DB_PASSWORD", DEFAULT_PASSWORD);
    }

    public static String getServerUrl() {
        String url = getUrl();
        int slashIndex = url.lastIndexOf('/');
        if (slashIndex < 0) {
            return url;
        }

        int queryIndex = url.indexOf('?', slashIndex);
        if (queryIndex >= 0) {
            return url.substring(0, slashIndex + 1) + url.substring(queryIndex);
        }

        return url.substring(0, slashIndex + 1);
    }

    private static String readSetting(String key, String fallback) {
        String envValue = System.getenv(key);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }

        String propertyValue = System.getProperty(key);
        if (propertyValue != null && !propertyValue.isBlank()) {
            return propertyValue;
        }

        return fallback;
    }
}
