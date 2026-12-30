#!/usr/bin/env sh
# Starts the Paisa backend on macOS or Linux. Needs JDK 21 and Maven.
cd "$(dirname "$0")" || exit 1
[ -f .env ] || { echo "The .env file is missing. Copy .env.example to .env and put your MySQL password in it."; exit 1; }
mvn spring-boot:run
