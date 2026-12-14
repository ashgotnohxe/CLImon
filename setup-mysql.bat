@echo off
cd /d "%~dp0"
javac --release 17 -encoding UTF-8 -d out data/Accounts.java data/SetupMySQL.java || exit /b 1
java -cp "out;mysql.jar" data.SetupMySQL
