package data;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Base64;
import java.util.Locale;
import model.User;

public class Database {
    private static Connection getConnection() throws SQLException {
        String name = System.getenv("CLI_MON_DB_USER");
        String password = System.getenv("CLI_MON_DB_PASSWORD");
        if (name == null || name.isBlank() || password == null) {
            throw new SQLException("Missing database credentials.");
        }
        String port = System.getProperty("cli.mon.port", "3306");
        String database = "cli_mon";
        String testName = System.getProperty("cli.mon.testDatabase");
        if (testName != null) {
            if (!testName.matches("cli_mon_test_[0-9a-f]{12}")) {
                throw new SQLException("Invalid test database name.");
            }
            database = testName;
        }
        String url = "jdbc:mysql://localhost:" + port + "/" + database + "?connectTimeout=5000";
        return DriverManager.getConnection(url, name, password);
    }

    // Only these characters may appear in a username in our SQL strings.
    private static String normalize(String username) {
        username = username.strip();
        if (!username.matches("[A-Za-z0-9_]{3,20}")) {
            throw new IllegalArgumentException("Use 3-20 letters (A-Z), digits or underscores.");
        }
        return username.toLowerCase(Locale.ROOT);
    }

    public static boolean signUp(String username, String password) throws SQLException {
        username = normalize(username);
        if (password.isBlank()) {
            throw new IllegalArgumentException("Password cannot be blank.");
        }
        String salt = PasswordUtil.newSalt();//calls the newsalt from the class passutil
        String hash = Base64.getEncoder().encodeToString(PasswordUtil.hash(password, salt));//convert byte array into string
        String sql = "INSERT INTO users (username, password_hash, password_salt) VALUES ('"
                + username + "', '" + hash + "', '" + salt + "')";
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {//that creates and return s the statement object
            statement.executeUpdate(sql);
            return true;
        } catch (SQLException error) {
            if (error.getErrorCode() == 1062) {
                return false;
            }
            throw error;
        }
    }

    public static User login(String username, String password) throws SQLException {
        username = normalize(username);
        String sql = "SELECT * FROM users WHERE username = '" + username + "'";
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(sql)) {
            if (!row.next()) {
                return null;
            }
            if (!PasswordUtil.matches(password, row.getString("password_salt"),
                    row.getString("password_hash"))) {
                return null;
            }
            return new User(row.getInt("id"), row.getString("username"),
                    row.getInt("total_wins"), row.getInt("total_losses"),
                    row.getInt("current_streak"), row.getInt("best_streak"));
        }
    }

    public static void saveStats(User user) throws SQLException {
        String sql = "UPDATE users SET total_wins = " + user.totalWins
                + ", total_losses = " + user.totalLosses
                + ", current_streak = " + user.currentStreak
                + ", best_streak = " + user.bestStreak + " WHERE id = " + user.id;
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {
            if (statement.executeUpdate(sql) != 1) {
                throw new SQLException("Player account missing.");
            }
        }
    }
}


