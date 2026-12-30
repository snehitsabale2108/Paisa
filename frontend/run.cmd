@echo off
rem Starts the Paisa screens. The first run installs the packages.
setlocal
cd /d "%~dp0"
where npm >nul 2>nul
if errorlevel 1 (
  echo Node.js was not found. Install Node.js 22 LTS or newer, then open a new terminal.
  exit /b 1
)
if not exist "node_modules" (
  echo Installing packages. This happens only once.
  call npm install
  if errorlevel 1 exit /b 1
)
call npm run dev
