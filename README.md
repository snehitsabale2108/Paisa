# Paisa

A personal finance app for India. It records your money, sorts payments by itself, watches budgets and bills, forecasts next month, tracks investments and net worth, and gives you one number: what is safe to spend today.

![Home](docs/screenshots/home.png)

## What you need

| Program | Version | Check it with |
|---|---|---|
| Java JDK | 21 or newer | `java -version` |
| MySQL | 8 or newer | `mysql --version` |
| Node.js | 22 LTS or newer | `node -v` |
| Python | 3.11 or newer | `python --version` |

Maven is downloaded for you if you do not have it. Docker and Redis are not needed.

## First run on Windows

**Set your MySQL password**

Open the `paisa` folder in VS Code. Open `backend/.env`, change `your_mysql_password` to your real MySQL password, and save. If the file is missing, copy `backend/.env.example` and name the copy `.env`. The `paisa` database is created for you.

**Start everything**

Press `Ctrl + Shift + B`. Three terminals open inside VS Code. The first run downloads packages, so give it a few minutes. They are ready when you see:

| Terminal | Text to look for |
|---|---|
| ML service | `Uvicorn running on http://127.0.0.1:8001` |
| Backend | `Started PaisaApplication` |
| Frontend | `Local: http://localhost:5173/` |

Without the shortcut, open three terminals and run `.\run.cmd` inside `ml-service`, `backend` and `frontend`.

**Open the app**

Go to <http://localhost:5173>. Choose **Look around with a sample account**, or create your own. The first account you create is also the admin.

On macOS or Linux, run `run.sh` in `ml-service` and `backend`, and `npm install && npm run dev` in `frontend`.

## If something goes wrong

| You see | Do this |
|---|---|
| `Access denied for user 'root'` | The password in `backend\.env` is wrong. |
| `Communications link failure` | MySQL is not running. Start it in Windows Services. |
| `release version 21 not supported` | An older Java is being used. Install JDK 21 and open a new terminal. |
| `Port 8080 was already in use` | Close the other program, or stop the old backend terminal with Ctrl+C. |
| "The smart service is not running" in the app | Start `ml-service\run.cmd`. |
| Forgot password, but no email arrives | Email is not set up, so the link is printed in the backend terminal. |

## Optional extras

All of them are settings in `backend\.env`. Restart the backend after a change.

- **Smarter chat with Ollama.** Remove the `#` in front of the three `PAISA_AI_` lines.
- **Google login.** Create an OAuth client ID in Google Cloud Console with `http://localhost:5173` as an allowed origin, and set `PAISA_GOOGLE_CLIENT_ID`.
- **Email.** Fill in the `MAIL_` lines. Gmail needs an app password.

## Tests

| Folder | Command |
|---|---|
| `backend` | `mvn test` |
| `ml-service` | `.venv\Scripts\python -m pytest` |
| `frontend` | `npm test` |

To measure the models again, run `.venv\Scripts\python -m app.evaluate` in `ml-service`. Results are in [ml-service/reports/evaluation.md](ml-service/reports/evaluation.md). They come from synthetic data, so say so in your report.

To make a sample bank statement for trying the import, run `.venv\Scripts\python -m scripts.generate_data` in `ml-service`.

## Folders

```
backend/      Java 21, Spring Boot: login, rules, database, API
ml-service/   Python, FastAPI: models, receipt reading, statements, reports
frontend/     React, TypeScript, Tailwind: the screens
docs/         Architecture, database diagram, API list
```

More: [Architecture](docs/ARCHITECTURE.md) and [API](docs/API.md).

## What differs from the first plan

| Plan | Here | Why |
|---|---|---|
| Docker, Testcontainers | Removed | You asked for no Docker, and Testcontainers needs it |
| Redis | Limits kept in memory | Redis has no normal Windows version, and one server does not need it |
| MinIO or S3 | `uploads` folder | Nothing extra to install. Only `FileStorage.java` changes later |
| Spring AI | A small client of our own | Works with Ollama and any OpenAI-style service |
| Tesseract or PaddleOCR | RapidOCR, which runs PaddleOCR models | Installs with pip |
| Google login with Spring OAuth2 | Google's sign-in button, checked by the backend | The app starts without Google keys |
| Playwright tests | Not included | Can be added later |

## Before you put it online

- Set a long `PAISA_JWT_SECRET` and `PAISA_ML_KEY`, `PAISA_SECURE_COOKIES=true` and `PAISA_DEMO=false`, and set `PAISA_APP_URL` to your web address.
- Use HTTPS and a MySQL user that can only reach the `paisa` database.
- Create your own account first, because the first account becomes the admin.
- Never open port 8001 to the internet.
