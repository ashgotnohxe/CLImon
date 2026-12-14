package data;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MatchStats {
    private final String id;
    private String name;
    private long wins;
    private long losses;
    private boolean sessionOnly;
    private long unconfirmed;

    // An empty ID means the player chose guest mode.
    public MatchStats(String id) {
        this.id = id;
        this.name = id.isEmpty() ? "Guest" : id;
        sessionOnly = id.isEmpty();
        if (!sessionOnly) {
            try (Connection db = Accounts.open()) {
                Standing score = load(db, id);
                name = score.getName();
                wins = score.getWins();
                losses = score.getLosses();
            } catch (SQLException error) {
                sessionOnly = true;
                System.out.println("Could not load scores. Run setup-mysql.bat. Scores are session only.");
            }
        }
    }

    static Standing load(Connection db, String id) throws SQLException {
        try (PreparedStatement query = db.prepareStatement(
                "SELECT display_name, wins, losses FROM players WHERE player_id = ?")) {
            query.setString(1, id);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new SQLException("Player missing");
                return new Standing(id, row.getString("display_name"), row.getLong("wins"), row.getLong("losses"));
            }
        }
    }

    static void save(Connection db, String id, boolean won) throws SQLException {
        String sql = won ? "UPDATE players SET wins = wins + 1 WHERE player_id = ?"
                         : "UPDATE players SET losses = losses + 1 WHERE player_id = ?";
        try (PreparedStatement update = db.prepareStatement(sql)) {
            update.setString(1, id);
            if (update.executeUpdate() != 1) throw new SQLException("Player missing");
        }
    }

    public void record(boolean won) {
        if (won) wins++;
        else losses++;
        if (sessionOnly) return;
        try (Connection db = Accounts.open()) {
            save(db, id, won);
        } catch (SQLException error) {
            unconfirmed++;
            System.out.println("Could not confirm this score was saved. Check MySQL and setup-mysql.bat.");
        }
    }

    /** Holds a player's saved scores or a row on the leaderboard. */
    public static class Standing {
        private final String id;
        private final String name;
        private final long wins;
        private final long losses;

        public Standing(String id, String name, long wins, long losses) {
            this.id = id;
            this.name = name;
            this.wins = wins;
            this.losses = losses;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public long getWins() { return wins; }
        public long getLosses() { return losses; }
    }

    public static List<Standing> leaderboard() throws SQLException {
        try (Connection db = Accounts.open()) {
            return leaderboard(db);
        }
    }

    static List<Standing> leaderboard(Connection db) throws SQLException {
        String sql = "SELECT player_id, display_name, wins, losses FROM players "
                + "ORDER BY wins DESC, losses ASC, player_id ASC LIMIT 10";
        ArrayList<Standing> players = new ArrayList<>();
        try (Statement query = db.createStatement();
             ResultSet rows = query.executeQuery(sql)) {
            while (rows.next()) {
                players.add(new Standing(rows.getString("player_id"), rows.getString("display_name"),
                        rows.getLong("wins"), rows.getLong("losses")));
            }
        }
        return players;
    }

    public String summary() {
        String label = id.isEmpty() ? "Guest" : name + " (" + id + ")";
        if (sessionOnly) label += " [session only]";
        return label + " | Played: " + (wins + losses) + " | Wins: " + wins
                + " | Losses: " + losses
                + (unconfirmed == 0 ? "" : " | Unconfirmed saves: " + unconfirmed);
    }
}
