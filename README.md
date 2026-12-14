# Wild Sigil Arena - CLI-mon

A turn-based monster battle game for the terminal, written in plain Java for a team of 3.
Pick a monster, choose one of three attacks each turn, the enemy hits back, and the
fight continues until one monster faints. The screen then shows **YOU WON!** or **YOU LOSE**.

Monsters are data, not code: each one is a single line in `data/monsters.txt`.

## Run the game on Windows

### Play without MySQL

Compile and run from PowerShell, then choose **3. Play as guest**.

```powershell
javac -d out Main.java model/*.java data/*.java battle/*.java ui/*.java
java -cp out Main
```

Guest stats stay in memory across fights and monster changes. Logout or exit clears them. A registered account named guest remains separate.

### Upgrade an existing database

If your users table predates loss tracking, run this once before logging in. Skip it for new installations. Existing scores stay intact and earlier losses are unknown, so the counter starts at zero.

```powershell
mysql -u root -p -e "source add_total_losses.sql"
```

Use a JDK (tested with 26), a running local MySQL server (tested with 8.0) and PowerShell in the project folder. The driver is in `lib/mysql-connector-j-26.10.0.jar`. If missing, download the platform-independent ZIP from [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/), extract it and copy the driver JAR into `lib/`. Keep just one version there.

### One-time database setup

Run this in PowerShell and enter your MySQL administrator password when prompted.

```powershell
mysql -u root -p -e "source database.sql"
```

Alternatively, open `database.sql` in MySQL Workbench and execute the whole script. Running it again preserves accounts. For a dedicated game login, run the following once in Workbench as an administrator after replacing the placeholder with a unique password.

```sql
CREATE USER 'cli_player'@'localhost' IDENTIFIED BY '<your database password>';
GRANT SELECT, INSERT, UPDATE ON cli_mon.users TO 'cli_player'@'localhost';
```

### Start a session

Set these variables in the same PowerShell window where you run Java. The credential prompt takes the MySQL password, not a player's game password. Substitute your own MySQL username if needed.

```powershell
$env:CLI_MON_DB_USER = "cli_player"
$env:CLI_MON_DB_PASSWORD = (Get-Credential -UserName $env:CLI_MON_DB_USER -Message "Enter MySQL password").GetNetworkCredential().Password
javac -d out Main.java model/*.java data/*.java battle/*.java ui/*.java
java -cp "out;lib/*" Main
```

Choose **2. Sign up**, then **1. Login**. Usernames are case-insensitive and allow 3 to 20 ASCII letters, digits or underscores. The Scanner displays passwords as you type, so use a separate demo password. Spaces and apostrophes in passwords count. Use one game window per account because simultaneous sessions can overwrite each other's scores.

If login cannot reach MySQL, check the service, credentials, table and driver. The default port is 3306. For a different port, use e.g. `java "-Dcli.mon.port=33317" -cp "out;lib/*" Main`. A failed save returns you to login to reload the last confirmed stats.

The attack animation uses ANSI codes. It works in the VS Code terminal. If the screen looks
garbled in another terminal, choose **2. Animation** in the main menu to turn it off.

Self-checks (damage formula, type chart, loader, a balance table):

```
javac -d out Main.java model/*.java data/*.java battle/*.java ui/*.java tests/battle/*.java
java -cp out battle.ProjectChecks
```

## Folder structure and who owns what

Only the owner edits a file. Ask the owner (or open a pull request) for changes.

| Person | Folder / files | Job |
|---|---|---|
| **A - Data and Monsters** | `model/` (`Move`, `Pokemon`), `data/` (`MonsterLoader`, `monsters.txt`) | Builds, stores and loads the monsters |
| **B - Battle Engine** | `battle/` (`Battle`, `TypeChart`, `Round`, `AttackResult`) | The rules of a fight: order, accuracy, damage, fainting |
| **C - Game Flow and Look** | `Main.java`, `ui/` (`Menu`, `Screens`, `BattleScreen`, `TerminalArena`, `AsciiArt`) | Menus, screens, ASCII art, animation, win/lose screens |

Team: Person A = ________, Person B = ________, Person C = ________

```
Main.java              (C)  start of the program
model/                 (A)  Move, Pokemon, User
data/                  (A)  MonsterLoader, monsters.txt, Database, PasswordUtil
battle/                (B)  Battle, TypeChart, Round, AttackResult
ui/                    (C)  Menu, Screens, BattleScreen, TerminalArena, AsciiArt
tests/                 (all) ProjectChecks + a bad-input test file
phase2_parked/         old draft code kept for phase 2 (not compiled)
```

Dependencies only point one way: `Main -> ui -> battle -> model <- data`.
`battle` never imports `ui`, so the rules can change without touching the screen code.

## The contracts between the three parts

1. `Pokemon` has name, type, hp, maxHp, attack, defense, speed and 3 moves. `Move` has name, type, power, accuracy, pp.
2. `MonsterLoader.loadAll("data/monsters.txt")` returns an `ArrayList<Pokemon>`.
3. A fight is `Battle battle = new Battle(player, enemy, random)`, then `battle.playRound(moveIndex)` until `battle.isOver()`; `battle.playerWon()` says who won. (Changed from the old `start()` so the engine has no screen code in it.)
4. `Pokemon.heal()` restores HP and all PP so a monster can be reused.

## How one turn works

1. `Main` loads the monsters (`MonsterLoader`) and shows the menus (`Menu`).
2. `Main` creates a `Battle` and hands it to `BattleScreen.run`.
3. `BattleScreen` lists the 3 moves and reads a number safely (`Menu.readChoice`).
4. `Battle.playRound(choice)` picks the enemy move, decides who is faster, and for each attack checks accuracy, looks up `TypeChart.effectiveness`, applies the damage formula and lowers HP. It returns a `Round`.
5. `TerminalArena` animates the round using the `AttackResult`s inside it, and `BattleScreen` prints the messages.
6. When a monster faints, `Main` saves the stats and shows `Screens.youWon` or `Screens.youLose`.

Damage formula: `(power x attack / defense) / 5 + 2`, then x type multiplier (2.0 / 0.5 / 1.0), then x a random 0.85 to 1.0.

## Add a monster (no Java change needed)

Add one line to `data/monsters.txt`:

```
name,type,hp,attack,defense,speed,move1,move2,move3
```

Each move is `name:type:power:accuracy:pp`. Types: Fire, Water, Grass, Normal.
Blank lines, `#` comments, missing fields, non-numbers and duplicate names are reported and skipped; they never crash the game.

## Where each syllabus topic is used

| Topic | Where |
|---|---|
| Classes, objects, constructors, `this`, `static` | `Move`, `Pokemon`, `Battle`, `Round`, `AttackResult`; static helpers in `TypeChart`, `Menu`, `Screens` |
| Encapsulation (private fields + getters) | everything in `model/` and `battle/` |
| Strings, `StringBuilder`, formatting | `Round` (joins messages), `TerminalArena` (draws frames), `MonsterLoader` (`split`, `strip`), `printf` in `Menu` |
| Arrays | `String[]` from `split`, ASCII art rows in `TerminalArena` / `AsciiArt` |
| Wrapper classes | `Integer.parseInt` in `Menu` and `MonsterLoader` |
| Exceptions (try / catch / finally, throw) | bad input in `Menu`, file errors in `MonsterLoader`, validation in `Move` / `Pokemon`, `Battle.playRound` |
| Collections | `ArrayList` (roster, moves), `HashSet` (duplicate names), `Random` |
| Threads | `Thread.sleep` and `InterruptedException` in `TerminalArena` |
| File handling | `FileReader` in `MonsterLoader` |

## JDBC walkthrough for the viva

1. **Login.** Main asks Menu for credentials. Database.login validates the name and converts it to lowercase. A Connection opens a session with MySQL. A Statement sends SQL. Its executeQuery method runs SELECT and returns a ResultSet containing matching rows. Calling next() moves to the first row or returns false when no account matches.
2. **Password check.** Signup generates a random salt for each user. PBKDF2 repeats a calculation using the password and salt to produce a hash. The salt makes identical passwords produce different hashes. Base64 stores these bytes as text. Login repeats the calculation and compares the result with the saved hash. Only the ID, username and counters enter the User object.
3. **Victory.** After BattleScreen.run completes, Main checks battle.playerWon(). User.recordWin adds one to lifetime wins and the current streak, then keeps the larger of the current and best streaks. Database.saveStats sends one UPDATE before the next menu. executeUpdate returns a row count for INSERT or UPDATE. The numeric primary key identifies exactly one account. UNIQUE prevents duplicate usernames.
4. **Defeat.** Main remembers the ended streak for the loss screen. User.recordLoss adds one to total losses and clears the current streak. Lifetime wins and the best record survive. Logout releases the User object. The next login reads the saved values.
5. **Cleanup.** Java's try-with-resources closes the ResultSet, Statement and Connection automatically, even on errors.

This classroom version uses Statement. Concatenating arbitrary input can let text change the SQL. Only validated usernames, generated Base64 strings and integer fields enter these queries. Passwords never enter SQL directly. Parameterized queries normally keep values separate from SQL and reduce the risk of mistakes when adding fields.

## Automated tests

From the project folder in PowerShell, run `.\test.cmd` to compile everything and check battle rules, monster data and temporary guest scores. The loader deliberately tests bad-monsters.txt and no-such-file.txt. Their warnings are expected. Look for "Offline checks passed".

For the full suite use a MySQL test login allowed to create and drop databases named cli_mon_test_* and read and write tables there. The normal cli_player permissions are insufficient. Use a separate PowerShell session for these credentials.

```powershell
$login = Get-Credential -Message "MySQL test account"
$env:CLI_MON_DB_USER = $login.UserName
$env:CLI_MON_DB_PASSWORD = $login.GetNetworkCredential().Password
.\test.cmd --mysql
```

The runner creates a uniquely named database using the users table from database.sql. It tests signup, login, separate accounts and saved scores by calling the same Java methods used during gameplay. It removes the test database in a finally block. If interrupted, check the printed database name for leftover test data. Look for "All data checks passed." A failed check exits with a nonzero code. Use the manual checks below for interactive menus.

## Manual account checks

Use a fresh test account. Total losses should change from zero to one on defeat and remain one when you return to that account. The three columns show values after each action.

| Action | Total wins | Current streak | Best streak |
|---|---:|---:|---:|
| Sign up and log in | 0 | 0 | 0 |
| Win six consecutive battles | 6 | 6 | 6 |
| Return to the menu, change monsters and back out | 6 | 6 | 6 |
| Log out, exit, restart and log in | 6 | 6 | 6 |
| Lose and check that Final streak shows 6 | 6 | 0 | 6 |
| Win the rematch | 7 | 1 | 6 |
| Sign in to a second new account | 0 | 0 | 0 |
| Return to the first account | 7 | 1 | 6 |
| Win six more in a row | 13 | 7 | 7 |

Try a duplicate name with different capitalization, an invalid name, blank and mismatched passwords, a wrong password and a password with an apostrophe. End input mid-fight with Ctrl+Z then Enter on Windows and verify unchanged stats. Test an unavailable database using an unused port. Check saved values in Workbench with the following query.

```sql
SELECT id, username, total_wins, total_losses, current_streak, best_streak FROM cli_mon.users;
```

Levels, powers and the drafts in `phase2_parked/` remain outside this release.

## Git workflow

`main` must always compile and run. Each person works on a branch (`feature/data`, `feature/battle`, `feature/ui`), commits small and often, and merges through a pull request that a teammate reviews.



