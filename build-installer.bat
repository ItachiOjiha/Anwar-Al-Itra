@echo off
cd /d "%~dp0"
title Build Anwar Al-Itra Installer
set CSC_IDENTITY_AUTO_DISCOVERY=false
where node >nul 2>nul || (echo Node.js is not installed. Get LTS from https://nodejs.org & pause & exit /b 1)
call npm install
if errorlevel 1 (echo npm install failed & pause & exit /b 1)
call npm run dist
if errorlevel 1 (echo Build failed. Use build-exe.bat instead, or send me the messages above. & pause & exit /b 1)
echo DONE. Installer is in the dist folder.
start "" dist
pause
