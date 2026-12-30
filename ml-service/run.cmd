@echo off
rem Starts the Paisa ML service. The first run installs the Python packages.
setlocal
cd /d "%~dp0"
set "PY=python"
where py >nul 2>nul
if not errorlevel 1 set "PY=py -3"
if not exist ".venv\Scripts\python.exe" (
  echo Making a Python environment...
  %PY% -m venv .venv
  if errorlevel 1 (
    echo Python was not found. Install Python 3.11 or newer, then open a new terminal.
    exit /b 1
  )
)
if not exist ".venv\installed.txt" (
  echo Installing packages. This happens only once and takes a few minutes.
  ".venv\Scripts\python.exe" -m pip install -r requirements.txt
  if errorlevel 1 (
    echo The packages could not be installed. Copy the red text above.
    exit /b 1
  )
  echo done> ".venv\installed.txt"
)
".venv\Scripts\python.exe" -m uvicorn app.main:app --host 127.0.0.1 --port 8001
