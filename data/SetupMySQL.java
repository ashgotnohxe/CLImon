package data;

import java.io.Console;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.*;
import java.util.Arrays;
import java.util.UUID;

/** Run once on each computer, or again to upgrade an older CLImon database. */
public class SetupMySQL {
    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Run setup-mysql.bat in an interactive terminal.");
            System.exit(1);
            return;
        }
        char[] password = console.readPassword("MySQL root password (hidden): ");
        if (password == null) {
            System.exit(1);
            return;
        }
        int status = 0;
        try {
            try (Connection admin = DriverManager.getConnection(Accounts.SERVER + Accounts.OPTIONS,
                    "root", new String(password)); Statement sql = admin.createStatement()) {
                sql.executeUpdate("CREATE DATABASE IF NOT EXISTS climon CHARACTER SET utf8mb4");
                sql.execute("USE climon");
                Accounts.createTable(admin);
                // Upgrade old databases without dropping accounts or resetting scores.
                for (String column : new String[]{"wins", "losses"}) {
                    if (!hasColumn(sql, column)) {
                        sql.executeUpdate("ALTER TABLE players ADD COLUMN " + column
                                + " BIGINT UNSIGNED NOT NULL DEFAULT 0");
                    }
                }
                if (!hasColumn(sql, "display_name")) {
                    sql.executeUpdate("ALTER TABLE players ADD COLUMN display_name VARCHAR(60) CHARACTER SET utf8mb4 NULL");
                }
                // Also repairs a partially completed upgrade.
                sql.executeUpdate("UPDATE players SET display_name = player_id WHERE display_name IS NULL");
                sql.executeUpdate("ALTER TABLE players MODIFY display_name VARCHAR(60) CHARACTER SET utf8mb4 NOT NULL");

                // Store a generated game password, never the MySQL root password.
                createGameKeyIfMissing();
                String key = Accounts.readGameKey();
                if (!validGameKey(key)) {
                    throw new IllegalArgumentException("Invalid local game key. Rename the key file and rerun setup.");
                }
                // The validated generated key contains no SQL quote characters.
                sql.executeUpdate("CREATE USER IF NOT EXISTS 'climon_game'@'localhost' IDENTIFIED BY '" + key + "'");
                sql.executeUpdate("GRANT SELECT, INSERT, UPDATE (wins, losses) ON climon.players TO 'climon_game'@'localhost'");
                // Repair a mismatch if the local key was lost or the MySQL password changed.
                try (Connection game = Accounts.open()) {
                    if (!game.isValid(5)) throw new SQLException("Game connection is not valid.");
                } catch (SQLException error) {
                    if (error.getErrorCode() != 1045) throw error;
                    sql.executeUpdate("ALTER USER 'climon_game'@'localhost' IDENTIFIED BY '" + key + "'");
                }
            }
            try (Connection game = Accounts.open()) {
                if (!game.isValid(5)) throw new SQLException("Game connection is not valid.");
                System.out.println("Connected to MySQL. CLImon setup complete.");
            }
        } catch (SQLException error) {
            System.err.println("MySQL setup failed (SQL state " + error.getSQLState()
                    + ", error " + error.getErrorCode() + "). Check MySQL service, root password and privileges.");
            status = 1;
        } catch (Exception error) {
            System.err.println("Setup failed: " + error.getMessage());
            status = 1;
        } finally {
            Arrays.fill(password, ' ');
        }
        if (status != 0) System.exit(status);
    }

    // Create a local credential only once. Existing installations keep their key.
    private static void createGameKeyIfMissing() throws IOException {
        File file = Accounts.KEY;
        if (!file.createNewFile()) return;
        boolean saved = false;
        try {
            // On Unix-like systems, restrict access before writing any secret.
            // Windows inherits the permissions of the user's home directory.
            if (File.separatorChar == '/') {
                if (!file.setReadable(false, false) || !file.setWritable(false, false)
                        || !file.setReadable(true, true) || !file.setWritable(true, true)) {
                    throw new IOException("Could not protect the local game key.");
                }
            }
            try (FileWriter writer = new FileWriter(file)) {
                writer.write("Aa7!" + UUID.randomUUID());
            }
            saved = true;
        } finally {
            if (!saved && !file.delete()) {
                System.err.println("Remove the incomplete local game key before retrying setup.");
            }
        }
    }

    // Check the generated credential before putting it into administrator SQL.
    private static boolean validGameKey(String key) {
        if (!key.startsWith("Aa7!") || key.length() != 40) return false;
        for (int i = 4; i < key.length(); i++) {
            char c = key.charAt(i);
            if (!(c >= '0' && c <= '9') && !(c >= 'a' && c <= 'f') && c != '-') {
                return false;
            }
        }
        return true;
    }

    private static boolean hasColumn(Statement sql, String column) throws SQLException {
        try (ResultSet found = sql.executeQuery("SHOW COLUMNS FROM players WHERE Field = '" + column + "'")) {
            return found.next();
        }
    }
}
