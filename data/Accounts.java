package data;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Accounts {
    static final String SERVER = "jdbc:mysql://localhost:3306/";
    // This application connects only to MySQL on the same computer.
    static final String OPTIONS = "?allowPublicKeyRetrieval=true&connectTimeout=5000&socketTimeout=10000";
    static final File KEY = new File(
            System.getProperty("user.home"), ".climon-mysql-key");

    static Connection open() throws SQLException {
        try {
            String password = readGameKey();
            return DriverManager.getConnection(SERVER + "climon" + OPTIONS, "climon_game", password);
        } catch (IOException error) {
            throw new SQLException("Run setup-mysql.bat first.", "08001", error);
        }
    }

    static String readGameKey() throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(KEY))) {
            String key = reader.readLine();
            if (key == null || key.isEmpty() || reader.readLine() != null) {
                throw new IOException("Invalid local game key. Run setup-mysql.bat.");
            }
            return key;
        }
    }

    static void createTable(Connection db) throws SQLException {
        try (Statement statement = db.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS players ("
                    + "player_id VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY, "
                    + "display_name VARCHAR(60) CHARACTER SET utf8mb4 NOT NULL, "
                    + "salt BINARY(16) NOT NULL, password_hash BINARY(32) NOT NULL, "
                    + "wins BIGINT UNSIGNED NOT NULL DEFAULT 0, "
                    + "losses BIGINT UNSIGNED NOT NULL DEFAULT 0) ENGINE=InnoDB");
        }
    }

    public static boolean validName(String name) {
        return name != null && !name.isBlank() && name.length() <= 60
                && name.chars().noneMatch(Character::isISOControl);
    }

    public static boolean validId(String id) {
        if (id == null || id.isEmpty() || id.length() > 20) return false;
        // allMatch checks that every character satisfies this simple lambda.
        return id.chars().allMatch(c -> (c >= 'A' && c <= 'Z')
                || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_');
    }

    public static boolean validPassword(char[] password) {
        if (password == null || password.length < 8 || password.length > 128) return false;
        for (char character : password) {
            if (!Character.isWhitespace(character)) return true;
        }
        return false;
    }

    // A different random salt per player makes identical passwords look different.
    private static byte[] hash(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec key = new PBEKeySpec(password, salt, 600000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(key).getEncoded();
        } finally {
            key.clearPassword();
        }
    }

    public static boolean register(String name, String id, char[] password)
            throws SQLException, GeneralSecurityException {
        try (Connection db = open()) {
            return register(db, name, id, password);
        }
    }

    static boolean register(Connection db, String name, String id, char[] password)
            throws SQLException, GeneralSecurityException {
        if (!validName(name) || !validId(id) || !validPassword(password)) {
            throw new IllegalArgumentException("Invalid account details.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String sql = "INSERT INTO players (player_id, display_name, salt, password_hash) VALUES (?, ?, ?, ?)";
        try (PreparedStatement insert = db.prepareStatement(sql)) {
            insert.setString(1, id);
            insert.setString(2, name.strip());
            insert.setBytes(3, salt);
            insert.setBytes(4, hash(password, salt));
            return insert.executeUpdate() == 1;
        } catch (SQLException error) {
            if (error.getErrorCode() == 1062 || "23505".equals(error.getSQLState())) {
                return false; // Duplicate player ID
            }
            throw error;
        }
    }

    public static boolean login(String id, char[] password)
            throws SQLException, GeneralSecurityException {
        try (Connection db = open()) {
            return login(db, id, password);
        }
    }

    static boolean login(Connection db, String id, char[] password)
            throws SQLException, GeneralSecurityException {
        if (!validId(id) || !validPassword(password)) return false;
        String sql = "SELECT salt, password_hash FROM players WHERE player_id = ?";
        try (PreparedStatement query = db.prepareStatement(sql)) {
            query.setString(1, id);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    return false;
                }
                byte[] enteredHash = hash(password, row.getBytes("salt"));
                return MessageDigest.isEqual(enteredHash, row.getBytes("password_hash"));
            }
        }
    }
}
