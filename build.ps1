package util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BookFetcher {
    private static final Pattern TITLE_PATTERN = Pattern.compile("\"title\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern AUTHORS_BLOCK_PATTERN = Pattern.compile("\"authors\"\\s*:\\s*\\[(.*?)]");
    private static final Pattern FIRST_STRING_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"");

    public static String[] fetchDetailsByISBN(String isbn) {
        // Returns [Title, Author]
        String[] localDetails = fetchFromLocalDatabase(isbn);
        if (localDetails != null) {
            return localDetails;
        }

        try {
            String normalizedIsbn = normalizeIsbn(isbn);
            if (normalizedIsbn == null) {
                return null;
            }

            String[] googleDetails = fetchFromGoogleBooks(normalizedIsbn);
            if (googleDetails != null) {
                return googleDetails;
            }

            String[] openLibraryDetails = fetchFromOpenLibrary(normalizedIsbn);
            if (openLibraryDetails != null) {
                return openLibraryDetails;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private static String normalizeIsbn(String isbn) {
        if (isbn == null) {
            return null;
        }

        String normalized = isbn.replaceAll("[^0-9Xx]", "");
        if (normalized.matches("\\d{10}|\\d{13}|\\d{9}[Xx]")) {
            return normalized.toUpperCase();
        }

        return null;
    }

    private static String[] fetchFromLocalDatabase(String isbn) {
        String normalizedIsbn = normalizeIsbn(isbn);
        if (normalizedIsbn == null) {
            return null;
        }

        try (Connection conn = DBConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement("SELECT title, author FROM books WHERE isbn = ?")) {
            ps.setString(1, normalizedIsbn);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[] { rs.getString("title"), rs.getString("author") };
                }
            }
        } catch (Exception ignored) {
        }

        return null;
    }

    private static String[] fetchFromGoogleBooks(String normalizedIsbn) throws Exception {
        URL url = new URL("https://www.googleapis.com/books/v1/volumes?q="
                + URLEncoder.encode("isbn:" + normalizedIsbn, StandardCharsets.UTF_8));
        String json = fetchUrl(url);
        if (json == null || json.isBlank()) {
            return null;
        }

        String title = extractFirstMatch(json, TITLE_PATTERN);
        String author = extractFirstArrayValue(json, AUTHORS_BLOCK_PATTERN);
        if (title == null) {
            return null;
        }

        return new String[] { title, author != null ? author : "Unknown Author" };
    }

    private static String[] fetchFromOpenLibrary(String normalizedIsbn) throws Exception {
        URL url = new URL("https://openlibrary.org/isbn/" + normalizedIsbn + ".json");
        String json = fetchUrl(url);
        if (json == null || json.isBlank()) {
            return null;
        }

        String title = extractFirstMatch(json, TITLE_PATTERN);
        if (title == null) {
            return null;
        }

        return new String[] { title, "Unknown Author" };
    }

    private static String fetchUrl(URL url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "LibrarySystem/1.0");
        conn.setRequestProperty("Accept", "application/json");
        conn.setConnectTimeout(2000);
        conn.setReadTimeout(2000);

        if (conn.getResponseCode() != 200) {
            return null;
        }

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private static String extractFirstMatch(String json, Pattern pattern) {
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return null;
        }

        return unescapeJson(matcher.group(1));
    }

    private static String extractFirstArrayValue(String json, Pattern arrayPattern) {
        Matcher arrayMatcher = arrayPattern.matcher(json);
        if (!arrayMatcher.find()) {
            return null;
        }

        Matcher valueMatcher = FIRST_STRING_PATTERN.matcher(arrayMatcher.group(1));
        if (!valueMatcher.find()) {
            return null;
        }

        return unescapeJson(valueMatcher.group(1));
    }

    private static String unescapeJson(String value) {
        return value
                .replace("\\\"", "\"")
                .replace("\\/", "/")
                .replace("\\\\", "\\")
                .replace("\\n", " ")
                .replace("\\r", " ")
                .replace("\\t", " ")
                .trim();
    }
}
