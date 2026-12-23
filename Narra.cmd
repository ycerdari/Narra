@echo off
setlocal
cd /d "%~dp0"
if not defined NARRA_DB_URL goto missing
if not defined NARRA_DB_USER goto missing
if not defined NARRA_DB_PASSWORD goto missing
rem Do not pass migration credentials to the desktop JVM.
set "FLYWAY_USER="
set "FLYWAY_PASSWORD="
set "FLYWAY_URL="
call mvnw.cmd javafx:run
if errorlevel 1 goto failed
exit /b 0

:missing
echo Narra needs NARRA_DB_URL, NARRA_DB_USER and NARRA_DB_PASSWORD in this Windows session.
echo Check the laptop setup section in README.md. No password belongs in this file.
:failed
pause
exit /b 1
