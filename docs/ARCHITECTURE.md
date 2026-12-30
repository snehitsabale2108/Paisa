# Architecture

```mermaid
flowchart LR
    B[Browser<br>React app] -->|/api| S[Spring Boot<br>port 8080]
    S --> D[(MySQL)]
    S --> F[uploads folder<br>receipt photos]
    S -->|private key| M[FastAPI ML service<br>port 8001, this computer only]
    S -.optional.-> L[Language model<br>such as Ollama]
    S -.optional.-> E[Email server]
```

- The browser talks only to Spring Boot.
- Spring Boot owns login, rules, totals and the database.
- The ML service sorts payments, forecasts, finds unusual payments, reads statements and receipts, and builds report files. It keeps no user data.
- When the ML service is off, the app still works. New payments stay uncategorized and the forecast becomes a 3-month average. Importing, receipt scanning and report files wait until it is back.

## How "safe to spend today" is worked out

1. Money in: what came in this month, or the average of the last three months if that is higher.
2. Take away what was spent before today, the bills and SIPs still due this month, this month's share of the goals, and money already invested this month.
3. If the bank, cash and UPI accounts hold less than that, use the accounts instead.
4. Share the rest over the days left in the month, and over at least seven days near the end of it.
5. Take away what was already spent today.

The code is in `insights/SafeToSpend.java`.

## How investments are stored

Money put into an investment is a `TRANSFER` with an `investment_id` and no second account. It leaves the bank balance but is never counted as spending. Taking money out is the same with a negative amount. Current values are typed in by the person.

## How the assistant answers

1. `QuestionParser` turns the question into one of 13 fixed queries, a category or shop, and a period.
2. Only if the wording is unclear and a language model is set up, the model picks one of the same 13 queries. Anything else it says is ignored.
3. MySQL adds up the numbers and Java writes the sentence. The model never does sums and never writes SQL.

The optional monthly summary is written by the model from facts we give it. `NumberGuard` throws the text away if it contains a number that was not in those facts.

## Security

- Passwords are hashed with BCrypt. Refresh and reset tokens are stored only as SHA-256 hashes.
- The access token lasts 15 minutes and lives in memory. The refresh token is an httpOnly, SameSite=Strict cookie.
- Every query includes the logged-in user's id.
- Login, chat, import, receipts and reports have limits on how often they can be called.
- Uploads are limited to 10 MB, and photos are checked by their content, not their name.
- Numbers of nine or more digits in statements are hidden before they are stored. Long numbers are also hidden before anything goes to a language model.
- Account data in MySQL is not encrypted field by field. Turn on disk encryption where you host it.

## Database

```mermaid
erDiagram
    users ||--o{ accounts : has
    users ||--o{ transactions : has
    users ||--o{ budgets : sets
    users ||--o{ goals : saves
    users ||--o{ investments : holds
    investments ||--o{ transactions : "is funded by"
    users ||--o{ recurring_payments : pays
    users ||--o{ notifications : gets
    users ||--o{ debts : owes
    users ||--o{ split_expenses : shares
    users ||--o{ refresh_tokens : "logs in with"
    accounts ||--o{ transactions : holds
    categories ||--o{ transactions : groups
    categories ||--o{ budgets : limits
    categories ||--o{ predictions : forecasts
    transactions ||--o{ anomalies : "is flagged by"
    transactions ||--o{ category_feedback : "is corrected by"
    split_expenses ||--o{ split_shares : "is divided into"
```

`src/main/resources/db/migration` holds the tables. To change them, add a new file such as `V3__add_column.sql`. Never edit a file that has already run.
