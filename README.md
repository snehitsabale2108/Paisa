<div align="center">

<img src="frontend/public/icon-192.png" width="96" alt="Paisa logo">

# Paisa

**Know what you can safely spend today.**

An AI personal finance manager for India. It records your money, sorts payments by itself, watches bills and budgets, tracks investments and forecasts next month.

![Java 21](https://img.shields.io/badge/Java-21-0b5d6b)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-0b5d6b)
![React 19](https://img.shields.io/badge/React-19-0b5d6b)
![TypeScript](https://img.shields.io/badge/TypeScript-7-0b5d6b)
![FastAPI](https://img.shields.io/badge/FastAPI-Python-0b5d6b)
![MySQL 8](https://img.shields.io/badge/MySQL-8-0b5d6b)

[Features](#features) · [Screenshots](#screenshots) · [Run it](#run-it-on-your-computer) · [Models](#machine-learning-results) · [Architecture](docs/ARCHITECTURE.md) · [API](docs/API.md)

</div>

![Paisa home screen](docs/screenshots/home.png)

## Why Paisa

Most expense apps show what you already spent. Paisa answers the question people really have: **how much can I spend today?** It adds up your income, takes away bills, SIPs, goals and past spending, and shares the rest over the days left. The whole sum is shown under the number, so nothing is hidden.

## Features

**Every day**
- Add a payment by typing `250 swiggy yesterday`, or by scanning a receipt photo
- Bank, UPI, cash and credit card accounts, with search, filters and tags
- Monthly budgets with alerts at 80% and 100%
- Savings goals, with a "what if I spent less?" simulator
- Bills and subscriptions that Paisa finds for you, with reminders

**Smart features**
- Payments are sorted automatically, and Paisa learns from your corrections
- Spending forecast for next month, per category
- Alerts for unusual and duplicate payments, always with the reason
- Financial health score with every part explained
- A chat assistant for questions like "How much did I spend on food in November?"

**Planning**
- Investments: mutual funds, stocks, FD, PPF, NPS and gold, with SIP reminders and net worth
- Loan planner that compares highest-interest-first with smallest-loan-first
- Splitting expenses with friends
- Statement import from CSV, Excel and PDF
- Monthly reports as PDF and Excel

**For everyone**
- English, Hindi and Marathi
- Light and dark mode, on phone and desktop, installable like an app
- Download all your data or delete your account at any time

## Screenshots

| Investments | Insights |
|---|---|
| ![Investments](docs/screenshots/investments.png) | ![Insights](docs/screenshots/insights.png) |

| Dark mode | Marathi |
|---|---|
| ![Dark mode](docs/screenshots/dark.png) | ![Marathi](docs/screenshots/marathi.png) |

<div align="center"><img src="docs/screenshots/phone.png" width="280" alt="Paisa on a phone"></div>

## How it works

```mermaid
flowchart LR
    B[React app] -->|/api| S[Spring Boot]
    S --> D[(MySQL)]
    S -->|private key| M[FastAPI ML service]
    S -.optional.-> L[Language model<br>such as Ollama]
```

- The browser talks only to Spring Boot, which owns login, rules and totals.
- The Python service sorts payments, forecasts, finds unusual payments, and reads statements and receipts. If it is off, the main app still works.
- **MySQL does the sums for chat answers, never an AI model.** An optional language model can only pick one of 13 fixed queries. Its monthly summaries are thrown away if they contain a number that was not in the facts.

More detail and the database diagram are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Tech stack

| Part | Built with |
|---|---|
| Frontend | React, TypeScript, Vite, Tailwind CSS, Radix UI, TanStack Query, React Hook Form, Zod, Recharts |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Flyway, JWT |
| ML service | Python, FastAPI, scikit-learn, XGBoost, pandas, RapidOCR, pdfplumber |
| Database | MySQL 8 |
| Tests | JUnit, pytest, Vitest, GitHub Actions |

## Run it on your computer

You need **JDK 21+**, **MySQL 8+**, **Node.js 22+** and **Python 3.11+**. Maven is downloaded for you on Windows. Docker is not needed.

**1. Get the code**

```powershell
git clone https://github.com/YOUR_USERNAME/paisa.git
cd paisa
```

**2. Add your MySQL password**

```powershell
copy backend\.env.example backend\.env
notepad backend\.env
```

Replace `your_mysql_password` with your own and save. The database is created automatically.

**3. Start the three parts**

In VS Code, press `Ctrl + Shift + B`. Or open three terminals in the project folder:

| Terminal | Command | Ready when you see |
|---|---|---|
| 1 | `cd ml-service; .\run.cmd` | `Uvicorn running on http://127.0.0.1:8001` |
| 2 | `cd backend; .\run.cmd` | `Started PaisaApplication` |
| 3 | `cd frontend; .\run.cmd` | `Local: http://localhost:5173/` |

The first run downloads packages and takes a few minutes. On macOS or Linux, install Maven, use `sh run.sh` in the first two folders, and `npm install && npm run dev` in `frontend`.

**4. Open the app**

Go to <http://localhost:5173> and choose **Look around with a sample account**, or create your own. The first account you create is the admin.

<details>
<summary><b>Something went wrong?</b></summary>

| You see | Do this |
|---|---|
| `Access denied for user 'root'` | The password in `backend/.env` is wrong. |
| `Communications link failure` | MySQL is not running. Start it in Windows Services. |
| `release version 21 not supported` | An older Java is being used. Install JDK 21 and open a new terminal. |
| `Port 8080 was already in use` | Stop the old backend terminal with `Ctrl + C`. |
| "The smart service is not running" | Start the ML service. |
| No password reset email | Email is not set up, so the link is printed in the backend terminal. |

</details>

<details>
<summary><b>Optional settings</b></summary>

All of these are in `backend/.env`. Restart the backend after a change.

| Setting | What it turns on |
|---|---|
| `PAISA_AI_URL`, `PAISA_AI_MODEL`, `PAISA_AI_KEY` | A language model such as Ollama, for unclear chat questions and monthly summaries |
| `PAISA_GOOGLE_CLIENT_ID` | The "Continue with Google" button |
| `MAIL_HOST`, `MAIL_USER`, `MAIL_PASSWORD` | Password reset and reminder emails |

</details>

## Machine learning results

Every model is compared with a simple baseline.

| Task | Measure | Baseline | Paisa |
|---|---|---|---|
| Sorting payments, known shops | Macro F1, higher is better | 0.784 | **0.984** |
| Sorting payments, new shops | Macro F1, higher is better | 0.730 | 0.730 |
| Next month's spending | Average error, lower is better | ₹1,363 | **₹1,246** |
| Unusual payments found | Recall, higher is better | 0.606 | **0.728** |
| Alerts that were right | Precision, higher is better | 0.768 | 0.771 |

> These numbers come from **synthetic data**, because real bank data is private. Expect lower results on real statements. For shops it has never seen, the model does no better than keyword rules. The full report is in [ml-service/reports/evaluation.md](ml-service/reports/evaluation.md).

## Tests

| Folder | Command | What is covered |
|---|---|---|
| `backend` | `mvn test` | Money sums, bill detection, loans, investments, chat questions |
| `ml-service` | `.venv\Scripts\python -m pytest` | Models, statement formats, receipt reading, reports |
| `frontend` | `npm test` | Quick add and number formats |

## Security

- Passwords are hashed with BCrypt, and login tokens are stored only as hashes.
- Users can reach only their own records. The admin sees counts, never anyone's transactions.
- Login, chat, import, receipt and report requests are rate limited.
- Uploads are limited to 10 MB, and long account numbers in statements are hidden before saving.
- Secrets stay in `backend/.env`, which Git ignores.

## Project structure

```
paisa/
├── frontend/     React screens, translations and styles
├── backend/      Spring Boot API, login, rules and database tables
├── ml-service/   Python models, receipt and statement reading, reports
└── docs/         Architecture, API list and screenshots
```

## Known limits

- There is no direct bank connection. In India that needs a licensed Account Aggregator partner, so Paisa uses statement import.
- Investment values are typed in by hand. There are no live prices.
- Chat answers and insights are in English, even when the screens are in Hindi or Marathi.

## What could come next

- Live mutual fund and stock prices
- Chat and insights in Hindi and Marathi
- Browser tests that run on every push

---

<div align="center">Paisa shows information about your own records. It is not financial advice.</div>