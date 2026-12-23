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
rem The per-user file key is protected by Windows DPAPI. Never echo it.
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $dir=Join-Path $env:LOCALAPPDATA 'Narra'; [void][IO.Directory]::CreateDirectory($dir); $file=Join-Path $dir 'pilot.key'; if(-not [IO.File]::Exists($file)){ $key=New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($key); $blob=[Security.Cryptography.ProtectedData]::Protect($key,$null,'CurrentUser'); $stream=[IO.File]::Open($file,'CreateNew','Write','None'); try{$stream.Write($blob,0,$blob.Length)}finally{$stream.Dispose()} }; $env:NARRA_FILE_KEY=[Convert]::ToBase64String([Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($file),$null,'CurrentUser')); & '.\mvnw.cmd' 'javafx:run'; exit $LASTEXITCODE"
if errorlevel 1 goto failed
exit /b 0

:missing
echo Narra needs NARRA_DB_URL, NARRA_DB_USER and NARRA_DB_PASSWORD in this Windows session.
echo Check the laptop setup section in README.md. No password belongs in this file.
:failed
pause
exit /b 1
