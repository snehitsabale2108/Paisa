"""Writes a synthetic bank statement you can import to try the app.

Run from the ml-service folder:  python -m scripts.generate_data --months 3 --out sample_statement.csv
"""
import argparse
import csv
import random
from datetime import date

from app.generator import narration, user_history

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--months", type=int, default=3)
    p.add_argument("--seed", type=int, default=21)
    p.add_argument("--out", default="sample_statement.csv")
    a = p.parse_args()
    rng = random.Random(a.seed)
    today = date.today()
    df = user_history(a.seed, a.months, today)
    rows = [(d, narration(rng, m), amt, None) for d, m, amt in zip(df["date"], df["merchant"], df["amount"])]
    for month in sorted({(d.year, d.month) for d, *_ in rows}):
        rows.append((date(*month, 1), "NEFT-SALARY CREDIT-PERSISTENT SYSTEMS SALARY", None, 52000.0))
    rows = sorted((r for r in rows if r[0] <= today), key=lambda r: r[0])
    balance = 40000.0
    with open(a.out, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["Date", "Narration", "Withdrawal Amt.", "Deposit Amt.", "Closing Balance"])
        for d, text, out, into in rows:
            balance += (into or 0) - (out or 0)
            w.writerow([d.strftime("%d/%m/%Y"), text, f"{out:.2f}" if out else "", f"{into:.2f}" if into else "", f"{balance:.2f}"])
    print(f"Wrote {len(rows)} transactions to {a.out}")
