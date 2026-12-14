package ui;

import java.util.ArrayList;
import java.util.Scanner;
import model.Pokemon;
import model.User;

/** Menus and safe number input. Owner: Person C. */
public class Menu {

    /** Asks until the player types a number in range. Returns -1 if the input ends. */
    public static int readChoice(Scanner input, String prompt, int minimum, int maximum) {
        while (true) {
            System.out.printf("%s [%d-%d]: ", prompt, minimum, maximum);
            if (!input.hasNextLine()) {
                System.out.println();
                return -1;
            }
            try {
                int choice = Integer.parseInt(input.nextLine().strip());
                if (choice >= minimum && choice <= maximum) {
                    return choice;
                }
            } catch (NumberFormatException error) {
                // Letters and blank lines fall through to the same message below.
            }
            System.out.println("Enter a number from " + minimum + " to " + maximum + ".");
        }
    }

    public static int accountMenu(Scanner input) {
        System.out.println("\n1. Login\n2. Sign up\n3. Play as guest\n4. Exit");
        return readChoice(input, "Choose an option", 1, 4);
    }

    public static String readText(Scanner input, String prompt) {
        System.out.print(prompt);
        if (!input.hasNextLine()) {
            return null;
        }
        return input.nextLine();
    }

    public static int mainMenu(Scanner input, User user, boolean animated) {
        System.out.println("\nWelcome, " + user.username);
        if (user.isGuest()) {
            System.out.println("Guest stats disappear when you log out or exit.");
        }
        System.out.println("Total wins: " + user.totalWins);
        System.out.println("Total losses: " + user.totalLosses);
        System.out.println("Current streak: " + user.currentStreak);
        System.out.println("Best streak: " + user.bestStreak);
        System.out.println("1. Play");
        System.out.println("2. Animation: " + (animated ? "ON" : "OFF"));
        System.out.println("3. Logout\n4. Exit");
        return readChoice(input, "Choose an option", 1, 4);
    }
    /** Returns the chosen monster, or null if the player went back. */
    public static Pokemon selectMonster(Scanner input, ArrayList<Pokemon> roster) {
        System.out.println("\n--- Choose your monster ---");
        for (int i = 0; i < roster.size(); i++) {
            Pokemon monster = roster.get(i);
            System.out.printf("%d. %-10s %-6s HP %3d | ATK %2d | DEF %2d | SPD %2d%n",
                    i + 1, monster.getName(), monster.getType(), monster.getMaxHp(),
                    monster.getAttack(), monster.getDefense(), monster.getSpeed());
        }
        System.out.println("0. Back");
        int choice = readChoice(input, "Choose a monster", 0, roster.size());
        return choice <= 0 ? null : roster.get(choice - 1);
    }
}


