package util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public final class StudentIdentifierResolver {

    private StudentIdentifierResolver() {
    }

    public static String resolveRollNo(Connection conn, String identifier) throws Exception {
        if (identifier == null) {
            return null;
        }

        String normalized = identifier.trim();
        if (normalized.isEmpty()) {
            return null;
        }

        String rollNo = findRollNoByRollNo(conn, normalized);
        if (rollNo != null) {
            return rollNo;
        }

        if (normalized.matches("\\d+")) {
            return findRollNoById(conn, normalized);
        }

        return null;
    }

    private static String findRollNoByRollNo(Connection conn, String rollNo) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT roll_no FROM users WHERE roll_no = ?")) {
            ps.setString(1, rollNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("roll_no");
                }
            }
        }
        return null;
    }

    private static String findRollNoById(Connection conn, String id) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT roll_no FROM users WHERE id = ?")) {
            ps.setInt(1, Integer.parseInt(id));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("roll_no");
                }
            }
        }
        return null;
    }
}
