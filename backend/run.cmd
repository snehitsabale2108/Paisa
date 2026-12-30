@echo off
rem Starts the Paisa backend. Uses Maven if you have it, otherwise downloads it once into .tools
setlocal
cd /d "%~dp0"
if not exist ".env" (
  echo The .env file is missing. Copy .env.example to .env and put your MySQL password in it.
  exit /b 1
)
where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install JDK 21, then open a new terminal.
  exit /b 1
)
where mvn >nul 2>nul
if not errorlevel 1 (
  call mvn spring-boot:run
  exit /b
)
set "MVN=%~dp0.tools\apache-maven-3.9.11\bin\mvn.cmd"
if not exist "%MVN%" (
  echo Downloading Maven. This happens only once.
  if not exist ".tools" mkdir ".tools"
  curl.exe -fL -o ".tools\maven.zip" https://archive.apache.org/dist/maven/maven-3/3.9.11/binaries/apache-maven-3.9.11-bin.zip
  if errorlevel 1 (
    echo Maven could not be downloaded. Check your internet connection.
    exit /b 1
  )
  tar.exe -xf ".tools\maven.zip" -C ".tools"
)
call "%MVN%" spring-boot:run
