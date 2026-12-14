package battle;

import data.MonsterLoader;
import java.util.ArrayList;
import java.util.Random;
import model.Move;
import model.Pokemon;

/**
 * Small self-check program (no JUnit). Run from the project folder:
 *   java -cp out battle.ProjectChecks
 * Lives in package battle so it can call the package-private damage formula.
 */
public class ProjectChecks {
    public static void main(String[] args) {
        checkPokemon();
        checkLoader();
        checkTypeChartAndDamage();
        checkBattle();
        System.out.println("All checks passed.");
        reportBalance(MonsterLoader.loadAll("data/monsters.txt"));
    }

    private static void checkPokemon() {
        Pokemon monster = fighter("Test", "Fire", 100);
        monster.takeDamage(Integer.MAX_VALUE);
        monster.getMoves().get(0).spendPp();
        check(monster.isFainted() && monster.getHp() == 0, "HP must stop at zero");
        monster.heal();
        check(monster.getHp() == 100, "heal() restores HP");
        check(monster.getMoves().get(0).getPp() == 10, "heal() restores PP");
        check(monster.healthBar().equals("[##########] 100/100"), "Health bar");
    }

    private static void checkLoader() {
        ArrayList<Pokemon> roster = MonsterLoader.loadAll("data/monsters.txt");
        check(roster.size() == 9, "Roster count");
        check(MonsterLoader.loadAll("tests/bad-monsters.txt").size() == 1,
                "Blank, short, non-numeric and duplicate rows are skipped");
        check(MonsterLoader.loadAll("no-such-file.txt").isEmpty(), "Missing file gives empty list");
    }

    private static void checkTypeChartAndDamage() {
        check(TypeChart.effectiveness("Fire", "Grass") == 2.0, "Super effective");
        check(TypeChart.effectiveness("Grass", "Fire") == 0.5, "Not very effective");
        check(TypeChart.effectiveness("Normal", "Fire") == 1.0, "Neutral");
        check(TypeChart.effectiveness("Water", "Water") == 1.0, "Same type is neutral");
        check(Battle.calculateDamage(40, 50, 50, 1.0, 1.0) == 10, "Damage formula (neutral)");
        check(Battle.calculateDamage(40, 50, 50, 2.0, 1.0) == 20, "Damage formula (super effective)");
        check(Battle.calculateDamage(1, 1, 999, 0.5, 0.85) == 1, "Damage is at least 1");
    }

    private static void checkBattle() {
        Pokemon player = fighter("Player", "Fire", 100);
        Pokemon enemy = fighter("Opponent", "Water", 100);
        Battle battle = new Battle(player, enemy, new Random(17));
        Round round = battle.playRound(0);
        check(round.getPlayerAttack() != null && round.getEnemyAttack() != null,
                "Both monsters attack when nobody faints");
        check(round.getPlayerAttack().getMoveType().equals("Fire"), "Player attack keeps its type");
        check(round.getMessage().indexOf("Player used") < round.getMessage().indexOf("Opponent used"),
                "Speed tie: player moves first");

        player.heal();
        Pokemon weak = fighter("Weak", "Water", 1);
        Battle knockout = new Battle(player, weak, new Random(17));
        Round finish = knockout.playRound(0);
        check(weak.isFainted() && finish.getEnemyAttack() == null && player.getHp() == 100,
                "A knockout blocks the reply");
        check(knockout.isOver() && knockout.playerWon(), "Player wins when the enemy faints");

        boolean rejected = false;
        try {
            new Battle(player, enemy, new Random(1)).playRound(9);
        } catch (IllegalArgumentException error) {
            rejected = true;
        }
        check(rejected, "Invalid move number is rejected");
    }

    private static Pokemon fighter(String name, String type, int hp) {
        ArrayList<Move> moves = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            moves.add(new Move(type + " Strike", type, 45, 100, 10));
        }
        return new Pokemon(name, type, hp, 50, 50, 50, moves);
    }

    /** Every monster fights every other monster 100 times with random moves. */
    private static void reportBalance(ArrayList<Pokemon> roster) {
        int[] wins = new int[roster.size()];
        int[] losses = new int[roster.size()];
        Random random = new Random(2468);
        for (int i = 0; i < roster.size(); i++) {
            for (int j = i + 1; j < roster.size(); j++) {
                for (int trial = 0; trial < 100; trial++) {
                    int p = trial % 2 == 0 ? i : j;   // alternate who is the "player"
                    int e = p == i ? j : i;
                    boolean playerWon = simulate(roster.get(p), roster.get(e), random);
                    wins[playerWon ? p : e]++;
                    losses[playerWon ? e : p]++;
                }
            }
        }
        System.out.println("Monster      Wins Losses  Win rate");
        for (int i = 0; i < roster.size(); i++) {
            double percent = 100.0 * wins[i] / (wins[i] + losses[i]);
            System.out.printf("%-12s %4d %6d %8.1f%%%n", roster.get(i).getName(),
                    wins[i], losses[i], percent);
        }
    }

    private static boolean simulate(Pokemon player, Pokemon enemy, Random random) {
        player.heal();
        enemy.heal();
        Battle battle = new Battle(player, enemy, random);
        while (!battle.isOver()) {
            Move move = player.randomMove(random);
            battle.playRound(move == null ? Battle.STRUGGLE : player.getMoves().indexOf(move));
        }
        return battle.playerWon();
    }

    private static void check(boolean passed, String description) {
        if (!passed) {
            throw new AssertionError(description);
        }
    }
}
