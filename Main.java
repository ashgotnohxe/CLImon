import data.Database;
import model.User;
import java.sql.SQLException;
import battle.Battle;
import data.MonsterLoader;
import java.util.ArrayList;
import java.util.Random;
import java.util.Scanner;
import model.Pokemon;
import ui.BattleScreen;
import ui.Menu;
import ui.Screens;

/** Entry point: loads the monsters and runs the menus. Owner: Person C. */
public class Main {
    private static final String ROSTER_PATH = "data/monsters.txt";

    public static void main(String[] args) {
        ArrayList<Pokemon> roster = MonsterLoader.loadAll(ROSTER_PATH);
        if (roster.size() < 2) {
            System.err.println("At least two valid monsters are required. Run from the project folder.");
            return;
        }

        Random random = new Random();
        Scanner input = new Scanner(System.in);
        boolean animated = true;
        User user = null;
        Screens.title();
        while (true) {
            if (user == null) {
                int option = Menu.accountMenu(input);
                if (option == 4 || option == -1) {
                    break;
                }
                if (option == 3) {
                    user = new User();
                    continue;
                }
                try {
                    user = authenticate(input, option);
                } catch (IllegalArgumentException error) {
                    System.out.println(error.getMessage());
                } catch (SQLException error) {
                    System.out.println("Check MySQL, database.sql, lib/ and CLI_MON_DB_USER / CLI_MON_DB_PASSWORD. Retry or exit.");
                }
                continue;
            }

            int option = Menu.mainMenu(input, user, animated);
            if (option == 1) {
                try {
                    if (!playSession(input, roster, random, animated, user)) {
                        break;
                    }
                } catch (SQLException error) {
                    System.out.println("Could not confirm the battle save. Log in again to reload your stats.");
                    user = null;
                }
            } else if (option == 2) {
                animated = !animated;
            } else if (option == 3) {
                user = null;
            } else {
                break;
            }
        }
        System.out.println("Thanks for playing.");
        input.close();
    }

    private static User authenticate(Scanner input, int option) throws SQLException {
        String username = Menu.readText(input, "Username: ");
        if (username == null) {
            return null;
        }
        String password = Menu.readText(input, "Password: ");
        if (password == null) {
            return null;
        }
        if (option == 2) {
            String confirmation = Menu.readText(input, "Confirm password: ");
            if (!password.equals(confirmation)) {
                System.out.println("Passwords do not match.");
            } else if (Database.signUp(username, password)) {
                System.out.println("Account created. Please log in.");
            } else {
                System.out.println("Username already taken.");
            }
            return null;
        }
        User user = Database.login(username, password);
        if (user == null) {
            System.out.println("Invalid username or password.");
        }
        return user;
    }

    /** Returns false if input ends during a battle. */
    private static boolean playSession(Scanner input, ArrayList<Pokemon> roster, Random random,
                                       boolean animated, User user) throws SQLException {
        Pokemon player = Menu.selectMonster(input, roster);
        if (player == null) {
            return true;
        }
        Pokemon previousEnemy = null;
        boolean keepPlaying = true;
        while (keepPlaying) {
            Pokemon enemy = pickEnemy(roster, player, previousEnemy, random);
            player.heal();
            enemy.heal();
            Battle battle = new Battle(player, enemy, random);
            boolean finished = BattleScreen.run(input, battle, player, enemy, animated);
            if (!finished) {
                return false;
            }
            int endedStreak = user.currentStreak;
            boolean won = battle.playerWon();
            if (won) {
                user.recordWin();
            } else {
                user.recordLoss();
            }
            if (!user.isGuest()) {
                Database.saveStats(user);
            }

            if (won) {
                Screens.youWon(player, enemy, user.currentStreak);
                System.out.println("1. Fight again\n2. Main menu");
            } else {
                Screens.youLose(player, enemy, endedStreak);
                System.out.println("1. Rematch with this monster\n2. Main menu");
            }
            keepPlaying = Menu.readChoice(input, "Choose an option", 1, 2) == 1;
            previousEnemy = enemy;
        }
        return true;
    }

    /** A random enemy that is not the player's monster (or the previous enemy, if avoidable). */
    private static Pokemon pickEnemy(ArrayList<Pokemon> roster, Pokemon player,
                                     Pokemon previousEnemy, Random random) {
        ArrayList<Pokemon> choices = new ArrayList<>(roster);
        choices.remove(player);
        if (choices.size() > 1) {
            choices.remove(previousEnemy);
        }
        return choices.get(random.nextInt(choices.size()));
    }
}

