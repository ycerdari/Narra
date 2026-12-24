@echo off
setlocal
cd /d "%~dp0"
echo Narra laptop pilot - Step 15 attendance upgrade
echo Use fictional data. This setup is for the local narra_dev database only.
if not defined NARRA_DB_USER goto missing
if not defined NARRA_DB_PASSWORD goto missing
if not defined FLYWAY_USER goto missing
if not defined FLYWAY_PASSWORD goto missing
where flyway >nul 2>nul
if errorlevel 1 goto missing
powershell.exe -NoProfile -Command "if ($env:NARRA_DB_URL -notmatch '^jdbc:mariadb://(localhost|127\.0\.0\.1)(:[0-9]+)?/narra_dev$' -or $env:FLYWAY_URL -ne $env:NARRA_DB_URL -or $env:FLYWAY_USER -eq $env:NARRA_DB_USER) {exit 1}"
if errorlevel 1 goto mismatch
set "FLYWAY_LOCATIONS=filesystem:src/main/resources/db/migration"
set "FLYWAY_SCHEMAS=narra_dev"
set "FLYWAY_DEFAULT_SCHEMA=narra_dev"
set "FLYWAY_CLEAN_DISABLED=true"
set "FLYWAY_BASELINE_ON_MIGRATE=false"
call flyway info
if errorlevel 1 goto failed
echo Check the target and the pending migrations above. Back up narra_dev before continuing.
choice /C YN /N /M "Existing pilot only. Expect V1-V5 applied, V6 pending. Backup confirmed and apply V6? [Y/N] "
if errorlevel 2 exit /b 0
if not errorlevel 1 exit /b 1
call flyway -target=6 migrate
if errorlevel 1 goto failed
call flyway validate
if errorlevel 1 goto failed
echo Upgrade validated. Sign in with your existing account.
set "NARRA_SETUP_TOKEN="
call Narra.cmd
exit /b %errorlevel%

:missing
echo Check Flyway on PATH and the Step 10 database environment variables. See README.md.
goto failed
:mismatch
echo Use the same local narra_dev JDBC URL for both accounts and separate application and Flyway users.
:failed
echo Upgrade stopped. Review the message above before retrying.
pause
exit /b 1
