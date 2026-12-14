@echo off
cd /d "%~dp0"
javac -d out Main.java model/*.java data/*.java battle/*.java ui/*.java tests/data/*.java tests/battle/*.java
if errorlevel 1 exit /b 1
java -cp out battle.ProjectChecks
if errorlevel 1 exit /b 1
java -cp "out;lib/*" data.DataChecks %*
