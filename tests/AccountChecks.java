package data;

import java.sql.*;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** MySQL integration checks. Test rows are rolled back, not committed. */
public class AccountChecks {
    public static void main(String[] args) throws Exception {
        try (Connection db = Accounts.open()) {
            try (Statement sql = db.createStatement();
                 ResultSet rows = sql.executeQuery("SELECT ENGINE FROM information_schema.tables "
                         + "WHERE table_schema = DATABASE() AND table_name = 'players'")) {
                if (!rows.next() || !"InnoDB".equalsIgnoreCase(rows.getString(1))) {
                    throw new SQLException("Tests require InnoDB.");
                }
            }
            runChecks(db);
        }
    }

    static void runChecks(Connection db) throws Exception {
        String id = "Test" + UUID.randomUUID().toString().substring(0, 8);
        String other = id + "B";
        String name = "Test Player";
        char[] password = "Example123".toCharArray();
        char[] wrong = "Different123".toCharArray();
        db.setAutoCommit(false);
        try {
            check(!Accounts.login(db, id, password), "Unknown ID");
            check(Accounts.register(db, name, id, password), "Register");
            check(!Accounts.register(db, "Different name", id, wrong), "Duplicate ID");
            check(Accounts.login(db, id, password), "Login");
            check(!Accounts.login(db, id, wrong), "Wrong password");
            check(!Accounts.login(db, id.toUpperCase(java.util.Locale.ROOT), password), "Case-sensitive ID");
            check(!Accounts.login(db, "' OR 1=1 --", password), "Invalid ID / injection rejected");
            check(matches(MatchStats.load(db, id), id, name, 0, 0), "Name and zero scores");
            MatchStats.save(db, id, true);
            MatchStats.save(db, id, false);
            MatchStats.save(db, id, true);
            check(matches(MatchStats.load(db, id), id, name, 2, 1), "Saved scores");
            check(Accounts.register(db, name, other, password), "Register second player");
            try (PreparedStatement query = db.prepareStatement("SELECT salt, password_hash FROM players WHERE player_id IN (?, ?)")) {
                query.setString(1, id);
                query.setString(2, other);
                try (ResultSet rows = query.executeQuery()) {
                    check(rows.next(), "First password row");
                    byte[] salt = rows.getBytes(1);
                    byte[] hash = rows.getBytes(2);
                    check(rows.next() && !Arrays.equals(salt, rows.getBytes(1))
                            && !Arrays.equals(hash, rows.getBytes(2)), "Same password has different salt and hash");
                }
            }
            // Large temporary scores make these rows rank ahead of ordinary game accounts.
            long high = 1_000_000_000_000L;
            try (PreparedStatement update = db.prepareStatement("UPDATE players SET wins = ?, losses = ? WHERE player_id = ?")) {
                update.setLong(1, high); update.setLong(2, 1); update.setString(3, id); update.executeUpdate();
                update.setLong(1, high - 1); update.setLong(2, 0); update.setString(3, other); update.executeUpdate();
            }
            List<MatchStats.Standing> board = MatchStats.leaderboard(db);
            check(before(board, id, other), "More wins first");
            check(matches(find(board, id), id, name, high, 1)
                    && matches(find(board, other), other, name, high - 1, 0), "Leaderboard row fields");
            MatchStats.save(db, other, true);
            board = MatchStats.leaderboard(db);
            check(before(board, other, id), "Fewer losses break ties");
            MatchStats.save(db, other, false);
            board = MatchStats.leaderboard(db);
            check(before(board, id, other), "ID breaks exact ties");
            // Synthetic test rows for the limit; not real accounts and never committed.
            try (PreparedStatement insert = db.prepareStatement("INSERT INTO players (player_id, display_name, salt, password_hash) VALUES (?, ?, ?, ?)")) {
                for (int i = 0; i < 10; i++) {
                    insert.setString(1, id + "_" + i);
                    insert.setString(2, "Temporary test row");
                    insert.setBytes(3, new byte[16]);
                    insert.setBytes(4, new byte[32]);
                    insert.executeUpdate();
                }
            }
            check(MatchStats.leaderboard(db).size() == 10, "Top 10 limit");
        } finally {
            db.rollback();
            Arrays.fill(wrong, ' ');
        }
        try {
            check(!Accounts.login(db, id, password) && !Accounts.login(db, other, password), "Test accounts rolled back");
        } finally {
            Arrays.fill(password, ' ');
            db.rollback();
            db.setAutoCommit(true);
        }
    }

    private static boolean matches(MatchStats.Standing score, String id, String name, long wins, long losses) {
        return score != null && score.getId().equals(id) && score.getName().equals(name)
                && score.getWins() == wins && score.getLosses() == losses;
    }

    private static MatchStats.Standing find(List<MatchStats.Standing> board, String id) {
        for (MatchStats.Standing player : board) {
            if (player.getId().equals(id)) return player;
        }
        return null;
    }

    private static boolean before(List<MatchStats.Standing> board, String first, String second) {
        int firstIndex = -1;
        int secondIndex = -1;
        for (int i = 0; i < board.size(); i++) {
            if (board.get(i).getId().equals(first)) firstIndex = i;
            if (board.get(i).getId().equals(second)) secondIndex = i;
        }
        return firstIndex >= 0 && secondIndex >= 0 && firstIndex < secondIndex;
    }

    private static void check(boolean passed, String name) {
        if (!passed) throw new AssertionError(name);
        System.out.println("Passed - " + name);
    }
}
