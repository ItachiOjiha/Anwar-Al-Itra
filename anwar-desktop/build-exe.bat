@echo off
cd /d "%~dp0"
title Build Anwar Al-Itra EXE
echo ==============================================
echo   Building Anwar Al-Itra  (Windows EXE)
echo ==============================================
where node >nul 2>nul
if errorlevel 1 (
  echo.
  echo [ERROR] Node.js is not installed.
  echo Install the LTS version from https://nodejs.org then run this file again.
  pause
  exit /b 1
)
echo.
echo [1/2] Installing tools - internet required, may take a few minutes...
call npm install
if errorlevel 1 (
  echo.
  echo [ERROR] npm install failed. Copy the red messages above and send them to me.
  pause
  exit /b 1
)
echo.
echo [2/2] Building the EXE ...
call npm run pack
if errorlevel 1 (
  echo.
  echo [ERROR] Build failed. Copy the messages above and send them to me.
  pause
  exit /b 1
)
echo.
echo DONE.
echo Your app is in:  dist\Anwar-Al-Itra-win32-x64\Anwar-Al-Itra.exe
echo Keep the whole folder together. Right-click the EXE and choose Send to - Desktop (create shortcut).
start "" "dist\Anwar-Al-Itra-win32-x64"
pause
