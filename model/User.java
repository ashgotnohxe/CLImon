package model;

public class User {
    public final int id;
    public final String username;
    public int totalWins;
    public int totalLosses;
    public int currentStreak;
    public int bestStreak;

    // Guests have no database row. MySQL assigns positive IDs to accounts.
    public User() {
        this(0, "Guest", 0, 0, 0, 0);
    }

    public boolean isGuest() {
        return id == 0;
    }

    public User(int id, String username, int totalWins, int totalLosses, int currentStreak, int bestStreak) {
        this.id = id;
        this.username = username;
        this.totalWins = totalWins;
        this.totalLosses = totalLosses;
        this.currentStreak = currentStreak;
        this.bestStreak = bestStreak;
    }

    public void recordWin() {
        totalWins++;
        currentStreak++;
        bestStreak = Math.max(bestStreak, currentStreak);
    }

    public void recordLoss() {
        totalLosses++;
        currentStreak = 0;
    }
}

