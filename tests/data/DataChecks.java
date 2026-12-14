package data;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import model.User;

public class DataChecks {
    private static final String PASSWORD = " test's password ";

    public static void main(String[] args) throws Exception {
        User guest = new User();
        check(guest.isGuest(), "Guest mode");
        guest.recordWin();
        guest.recordWin();
        guest.recordLoss();
        stats(guest, 2, 1, 0, 2, "Guest win and loss counters");
        stats(new User(), 0, 0, 0, 0, "New guest starts fresh");

        if (args.length == 0) {
            System.out.println("Offline checks passed. Use --mysql for database checks.");
            return;
        }
        if (args.length != 1 || !args[0].equals("--mysql")) {
            throw new IllegalArgumentException("Expected --mysql or no arguments.");
        }
        testDatabase();
        System.out.println("All data checks passed.");
    }

    private static void testDatabase() throws Exception {
        String name = System.getenv("CLI_MON_DB_USER");
        String password = System.getenv("CLI_MON_DB_PASSWORD");
        if (name == null || password == null) {
            throw new IllegalStateException("Set CLI_MON_DB_USER and CLI_MON_DB_PASSWORD first.");
        }
        String port = System.getProperty("cli.mon.port", "3306");
        String url = "jdbc:mysql://localhost:" + port + "/?connectTimeout=5000";
        String database = "cli_mon_test_" + UUID.randomUUID().toString().substring(24);
        // Use only the table definition, never the USE cli_mon line.
        String schema = Files.readString(Path.of("database.sql"));
        String table = schema.substring(schema.indexOf("CREATE TABLE"), schema.lastIndexOf(';'));

        try (Connection connection = DriverManager.getConnection(url, name, password);
             Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE DATABASE " + database);
            System.out.println("Created " + database);
            try {
                sql.execute("USE " + database);
                sql.executeUpdate(table);
                System.setProperty("cli.mon.testDatabase", database);
                checkAccounts();
            } finally {
                System.clearProperty("cli.mon.testDatabase");
                sql.executeUpdate("DROP DATABASE " + database);
                System.out.println("Removed " + database);
            }
        }
    }

    private static void checkAccounts() throws Exception {
        check(Database.signUp(" Alex ", PASSWORD), "Signup with spaces and apostrophe in password");
        check(!Database.signUp("ALEX", PASSWORD), "Duplicate username rejected");
        check(Database.login("alex", "wrong") == null, "Wrong password rejected");
        check(Database.login("missing", PASSWORD) == null, "Unknown account rejected");
        User player = Database.login("Alex", PASSWORD);
        stats(player, 0, 0, 0, 0, "New account");
        for (int i = 0; i < 6; i++) {
            player.recordWin();
            Database.saveStats(player);
        }
        player = Database.login("alex", PASSWORD);
        stats(player, 6, 0, 6, 6, "Six wins survive login");
        player.recordLoss();
        Database.saveStats(player);
        player = Database.login("alex", PASSWORD);
        stats(player, 6, 1, 0, 6, "Loss resets streak and preserves best");
        player.recordWin();
        Database.saveStats(player);
        check(Database.signUp("guest", PASSWORD), "Second account created");
        User other = Database.login("guest", PASSWORD);
        check(other != null && !other.isGuest(), "Registered guest name works");
        stats(other, 0, 0, 0, 0, "Independent scores");
        stats(Database.login("alex", PASSWORD), 7, 1, 1, 6, "Rematch result saved");
    }

    private static void stats(User user, int wins, int losses, int streak, int best, String label) {
        check(user != null && user.totalWins == wins && user.totalLosses == losses
                && user.currentStreak == streak && user.bestStreak == best, label);
    }

    private static void check(boolean passed, String label) {
        if (!passed) {
            throw new AssertionError("FAIL: " + label);
        }
        System.out.println("PASS: " + label);
    }
}
