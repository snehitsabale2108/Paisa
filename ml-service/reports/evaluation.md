# Model evaluation

All numbers below come from synthetic transactions made by `app/generator.py`. No real bank data was used, so expect
real-world results to be lower. The generator also contains the festival-season pattern that the forecast model learns.

## Categorization (macro F1, higher is better)

| Test set | Rows | Keyword rules (baseline) | TF-IDF + Logistic Regression | Used in the app (rules, then model) |
|---|---|---|---|---|
| Merchants seen in training | 1891 | 0.784 | 0.99 | 0.984 |
| Merchants never seen before | 2546 | 0.73 | 0.287 | 0.73 |

## Next-month forecast (lower is better)

7680 predictions for people the model never saw.

| Method | MAE (₹) | MAPE (%) |
|---|---|---|
| 3-month average (baseline) | 1363.0 | 56.9 |
| XGBoost | 1245.6 | 49.6 |

| Category | Average MAE (₹) | XGBoost MAE (₹) |
|---|---|---|
| Bills & Utilities | 2013 | 1859 |
| Education | 1630 | 1310 |
| Entertainment | 920 | 851 |
| Food & Dining | 1529 | 1448 |
| Fuel | 1708 | 1597 |
| Gifts & Donations | 1036 | 889 |
| Groceries | 1976 | 1840 |
| Health | 951 | 917 |
| Loan & EMI | 89 | 90 |
| Other | 1546 | 1400 |
| Personal Care | 740 | 671 |
| Rent | 213 | 233 |
| Shopping | 3408 | 3239 |
| Subscriptions | 22 | 28 |
| Transport | 723 | 681 |
| Travel | 2885 | 2395 |

## Unusual transactions

180 oversized payments (4 to 12 times normal) were hidden among 16858 transactions.

| Method | Precision | Recall |
|---|---|---|
| Z-score per category (baseline) | 0.768 | 0.606 |
| Isolation Forest | 0.801 | 0.717 |
| Used in the app (either one, at least 2.5 times normal) | 0.771 | 0.728 |
