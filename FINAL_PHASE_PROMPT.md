# CLI-mon final phase — JDBC accounts and persistent wins

Implement the following changes directly in my existing Java CLI-mon project. The README calls it Wild Sigil Arena. Keep the existing game and title. I need to explain the code during a college viva, so prioritize clear control flow, descriptive names and small methods. Read the current files before editing. Deliver working code, setup instructions and test results.

## 1. Stay close to the existing project

- Keep plain Java, javac, java, the existing packages and the single Scanner created in Main.java. Use ordinary loops, if/else, simple classes and short comments explaining why important steps happen.
- Use MySQL with MySQL Connector/J as the default JDBC setup. Keep the driver JAR in lib/ and document how to obtain it. Avoid Maven, Spring, Hibernate, connection pools, repository interfaces, streams and lambdas.
- Use ordinary java.sql.Statement created with connection.createStatement(). Use executeQuery for SELECT and executeUpdate for INSERT and UPDATE. Do not use PreparedStatement in this classroom version. Use try-with-resources for Connection, Statement and ResultSet. Explain it briefly in the README.
- Keep data/monsters.txt and data/MonsterLoader.java as the roster source. Leave battle/, the combat models, ASCII art, animation, enemy selection, healing and rematch behavior intact. Keep SQL out of Battle and the UI. Leave phase2_parked/ alone. Do not add levels, powers, leaderboards or saved mid-battle progress.

## 2. Create a small database

Add database.sql at the project root. Make it safe to run again without deleting any accounts. Create a database named cli_mon and a users table with these columns.

| Column | MySQL definition |
| --- | --- |
| id | INT AUTO_INCREMENT PRIMARY KEY |
| username | VARCHAR(20) NOT NULL UNIQUE |
| password_hash | VARCHAR(128) NOT NULL |
| password_salt | VARCHAR(64) NOT NULL |
| total_wins | INT NOT NULL DEFAULT 0 |
| current_streak | INT NOT NULL DEFAULT 0 |
| best_streak | INT NOT NULL DEFAULT 0 |

One row per account is enough. Store cumulative wins, consecutive wins since the last defeat and the highest streak ever achieved. Do not create a row for every battle.

## 3. Organize the Java changes

Use this minimal structure, adapting method signatures to the actual code.

- model/User.java holds id, username, totalWins, currentStreak and bestStreak. Keep passwords out of this object.
- data/Database.java provides getConnection(), signUp(), login() and saveStats(). Use DriverManager.getConnection with a local JDBC URL. Read database credentials from environment variables such as CLI_MON_DB_USER and CLI_MON_DB_PASSWORD. Keep actual credentials out of source control. A short-lived connection per operation is fine.
- data/PasswordUtil.java isolates password handling. Use Java's built-in PBKDF2WithHmacSHA256 with a fresh 16-byte SecureRandom salt per account, 600000 iterations and a 256-bit result. Store salt and hash as Base64. Compare derived bytes with MessageDigest.isEqual. Keep the algorithm settings in named constants and explain salt and hashing in plain language.
- ui/Menu.java handles menu display and input. Reuse Menu.readChoice and its -1 end-of-input convention. Use hasNextLine before reading text. Never create another Scanner for System.in.
- Main.java owns the logged-in User, menu loops and battle result updates. Reuse Screens.youWon and Screens.youLose.

## 4. Handle authentication with ordinary Statement

Because Statement builds SQL strings, strictly control every value inserted into SQL.

- Apply the same username rules before every signup and login query. Strip outer whitespace, accept only a full match of [A-Za-z0-9_]{3,20}, then convert to lowercase with Locale.ROOT. Explain that usernames are case-insensitive. Reject invalid input before querying. Use fixed SQL table and column names.
- For signup, ask for username, password and confirmation. Reject blank or mismatched passwords. Preserve password characters including spaces and apostrophes. Generate the salt and hash in Java. Only the validated username and generated Base64 values may enter the INSERT. Never concatenate a raw password into SQL, store it as plaintext or print it in logs.
- Enforce uniqueness in MySQL. Handle duplicate usernames with a friendly message. Other database failures must be reported separately. On success return to the login menu.
- For login, SELECT the account by validated username only. Use ResultSet.next(), verify the password in Java using the stored salt, and load all three saved counters into the User. For a missing user or wrong password show the same message, "Invalid username or password." Allow another attempt.
- For saveStats, use one UPDATE containing all three integer counters with WHERE id = the logged-in user's numeric database ID. Never accept the ID or counters from keyboard input. Check that exactly one row was updated.
- Explain the limitations of Statement in the README and why parameterized queries are usually preferred. Keep this implementation suitable for a local classroom demo.

## 5. Implement two simple menus

Preserve roster validation and Screens.title(). Start with no logged-in user.

    1. Login
    2. Sign up
    3. Exit

After login, show the real username and saved values each time the main menu opens. For example,

    Welcome, alex
    Total wins       12
    Current streak    6
    Best streak       8

    1. Play
    2. Animation ON/OFF
    3. Logout
    4. Exit

Replace the existing "Best streak this session" label and update Menu.mainMenu's parameters, choice range, comments and callers. Preserve the animation toggle. Logout clears the active user and returns to the authentication menu. Exit closes the program cleanly. Neither action changes stored stats. Require login before playing. Use loops instead of calling menus recursively.

## 6. Fix streak handling at the exact battle boundary

Currently Main.main keeps a local best, and playSession initializes streak and bestStreak to zero every time Play is selected. Remove this session-only bookkeeping and the Math.max call around playSession. Pass the active User into playSession. Returning to the menu must never reset a streak.

1. If Menu.selectMonster returns null, go back without updating the database.
2. Keep the existing fight setup and BattleScreen.run call. If it returns false, input ended before completion. Exit cleanly without recording a result.
3. Only after a completed battle, use battle.playerWon() to determine the outcome.
4. On victory, increase totalWins and currentStreak by one. Set bestStreak to Math.max(bestStreak, currentStreak). Save immediately and pass the updated current streak to Screens.youWon.
5. On defeat, copy currentStreak into a local variable named endedStreak. Set only currentStreak to zero and save immediately. Pass endedStreak to Screens.youLose so its "Final streak" message still shows the streak that just ended.
6. Save once per completed battle before offering Fight again, Rematch or Main menu. Never count individual turns. Do not wait until logout to save. Changing monsters, toggling animation, going back, logging out and restarting must preserve the current streak.
7. If saving fails, explain that the result could not be confirmed. Stop further play with stale stats and require a fresh login to reload the database. Do not display a successful save or silently start over at zero. Handle connection failures with a useful message and a way to retry or exit.

## 7. Verify the implementation

Run the existing battle.ProjectChecks without requiring a database for those battle checks. Compile all changed files. Test with a separate local test account if MySQL is available. Include the following manual checklist in README.md.

| Action | Expected total wins / current streak / best streak |
| --- | --- |
| Create and log in as a new user | 0 / 0 / 0 |
| Win six completed fights | 6 / 6 / 6 |
| Return to the menu, select another monster, then back out | 6 / 6 / 6 |
| Log out, exit, restart and log in again | 6 / 6 / 6 |
| Lose the next fight | 6 / 0 / 6 and the loss screen shows Final streak 6 |
| Win a rematch | 7 / 1 / 6 |
| Log in as a different new user | 0 / 0 / 0 |
| Log back into the first account | 7 / 1 / 6 |

Also check duplicate signup including case variations, invalid usernames, wrong passwords, a password containing an apostrophe, input ending mid-fight, a database outage and a streak exceeding the previous record. Verify stored values with a SELECT that excludes password fields.

## 8. Deliver the finished project

Update README.md with MySQL setup, running database.sql, driver placement, PowerShell environment variable examples using placeholders, and tested compile, run and test commands. Use the Windows classpath form java -cp "out;lib/*" Main. Update the old phase planning note to reflect what was implemented.

Finish with a short summary of changed files, tests actually run, anything unverified and a beginner-friendly viva walkthrough. Trace one login and one victory from Main through JDBC to the users row. Explain Connection, Statement, ResultSet, executeQuery, executeUpdate, the primary key, the unique username and why the three counters behave differently after a loss.
