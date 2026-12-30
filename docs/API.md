# API

The same list, with every field, opens at <http://localhost:8080/api/docs> while the backend runs.

Every address except `/api/auth/*` needs `Authorization: Bearer <accessToken>`. Errors look like `{"message": "...", "fields": {}}`.

## accounts

| Method | Address | What it does |
|---|---|---|
| GET | `/api/accounts` | List |
| POST | `/api/accounts` | Create |
| PUT | `/api/accounts/{id}` | Update |
| DELETE | `/api/accounts/{id}` | Delete |

## admin

| Method | Address | What it does |
|---|---|---|
| GET | `/api/admin/overview` | Overview |
| GET | `/api/admin/categories` | Defaults |
| POST | `/api/admin/categories` | Add |
| PUT | `/api/admin/categories/{id}` | Only the look can change. The names of built-in categories are the labels the model was trained on. |
| POST | `/api/admin/retrain` | Trains the categorizer again with the corrections people made to built-in categories. |

## analytics

| Method | Address | What it does |
|---|---|---|
| GET | `/api/analytics/summary` | Summary |
| GET | `/api/analytics/categories` | Categories |
| GET | `/api/analytics/trends` | Trends |

## assistant

| Method | Address | What it does |
|---|---|---|
| POST | `/api/assistant/chat` | Chat |

## auth

| Method | Address | What it does |
|---|---|---|
| GET | `/api/auth/config` | Tells the login page which options to show. |
| POST | `/api/auth/register` | Register |
| POST | `/api/auth/login` | Login |
| POST | `/api/auth/demo` | Demo |
| POST | `/api/auth/google` | Google |
| POST | `/api/auth/refresh` | Refresh |
| POST | `/api/auth/logout` | Logout |
| POST | `/api/auth/forgot` | Forgot |
| POST | `/api/auth/reset` | Reset |

## bills

| Method | Address | What it does |
|---|---|---|
| GET | `/api/bills` | List |
| POST | `/api/bills` | Create |
| PUT | `/api/bills/{id}` | Update |
| DELETE | `/api/bills/{id}` | Delete |
| POST | `/api/bills/detect` | Detect |
| POST | `/api/bills/{id}/pay` | Pay |

## budgets

| Method | Address | What it does |
|---|---|---|
| GET | `/api/budgets` | List |
| POST | `/api/budgets` | Creates the budget, or changes it when the category already has one this month. |
| DELETE | `/api/budgets/{id}` | Delete |
| POST | `/api/budgets/copy-previous` | Copy |
| GET | `/api/budgets/suggestions` | Suggestions |

## categories

| Method | Address | What it does |
|---|---|---|
| GET | `/api/categories` | List |
| POST | `/api/categories` | Create |
| PUT | `/api/categories/{id}` | Update |
| DELETE | `/api/categories/{id}` | Delete |

## debts

| Method | Address | What it does |
|---|---|---|
| GET | `/api/debts` | List |
| GET | `/api/debts/plan` | Plan |
| POST | `/api/debts` | Create |
| PUT | `/api/debts/{id}` | Update |
| DELETE | `/api/debts/{id}` | Delete |

## goals

| Method | Address | What it does |
|---|---|---|
| GET | `/api/goals` | List |
| POST | `/api/goals` | Create |
| PUT | `/api/goals/{id}` | Update |
| DELETE | `/api/goals/{id}` | Delete |
| POST | `/api/goals/{id}/add` | Add |
| POST | `/api/goals/what-if` | What if |

## imports

| Method | Address | What it does |
|---|---|---|
| POST | `/api/imports/statement` | Read |
| POST | `/api/imports/save` | Save |

## insights

| Method | Address | What it does |
|---|---|---|
| GET | `/api/insights/safe-to-spend` | Safe to spend |
| GET | `/api/insights/health-score` | Health score |
| GET | `/api/insights/forecast` | Forecast |
| GET | `/api/insights/monthly` | Monthly |
| GET | `/api/insights/anomalies` | Open |
| POST | `/api/insights/anomalies/scan` | Scan |
| POST | `/api/insights/anomalies/{id}` | Answer |

## investments

| Method | Address | What it does |
|---|---|---|
| GET | `/api/investments` | Holdings, totals, net worth and latest payments |
| POST | `/api/investments` | Create |
| PUT | `/api/investments/{id}` | Update, also used for a new value |
| DELETE | `/api/investments/{id}` | Delete. Payments already made stay in the transaction list. |
| POST | `/api/investments/{id}/move` | Add money, or take it out with a negative amount |
| POST | `/api/investments/{id}/sip` | Record this month's SIP |
| DELETE | `/api/investments/moves/{transactionId}` | Take back money that was added by mistake |

## notifications

| Method | Address | What it does |
|---|---|---|
| GET | `/api/notifications` | List |
| POST | `/api/notifications/read` | Read |

## receipts

| Method | Address | What it does |
|---|---|---|
| POST | `/api/receipts` | Scan |
| GET | `/api/receipts/{name}` | The folder is chosen by the logged-in user's id, so nobody can open another person's receipt. |

## reports

| Method | Address | What it does |
|---|---|---|
| GET | `/api/reports/monthly` | Monthly |

## splits

| Method | Address | What it does |
|---|---|---|
| GET | `/api/splits` | List |
| POST | `/api/splits` | Create |
| POST | `/api/splits/settle` | Settle |
| DELETE | `/api/splits/{id}` | Delete |

## transactions

| Method | Address | What it does |
|---|---|---|
| GET | `/api/transactions` | List |
| POST | `/api/transactions` | Create |
| PUT | `/api/transactions/{id}` | Update |
| DELETE | `/api/transactions/{id}` | Delete |
| POST | `/api/transactions/suggest` | Suggests a category while the person is typing. An empty answer means the ML service is off. |
| POST | `/api/transactions/categorize-pending` | Categorize pending |
| GET | `/api/transactions/export` | Export |

## me

| Method | Address | What it does |
|---|---|---|
| GET | `/api/me` | Me |
| PUT | `/api/me` | Update |
| POST | `/api/me/password` | Change password |
| GET | `/api/me/export` | Everything Paisa holds about this person, in one file. |
| DELETE | `/api/me` | Removes the account and, through the foreign keys, every record that belongs to it. |

## ML service (internal, port 8001)

Needs the `X-Paisa-Key` header. Only the backend calls it.

| Method | Address | What it does |
|---|---|---|
| GET | `/health` | Is it running, and which models are loaded |
| POST | `/categorize` | Category for each payment |
| POST | `/forecast` | Next month per category |
| POST | `/anomaly` | Unusual payments with a reason |
| POST | `/retrain` | Train again with corrections |
| GET | `/metrics` | Model versions and test results |
| POST | `/statement` | Read a CSV, Excel or PDF statement |
| POST | `/receipt` | Read a receipt photo |
| POST | `/report/pdf`, `/report/xlsx` | Build the monthly report file |
