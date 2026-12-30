"""Compares every model with its simple baseline and writes reports/evaluation.md and evaluation.json.

Run from the ml-service folder:  python -m app.evaluate
"""
import json
import random
from datetime import date

import numpy as np
import pandas as pd
from sklearn.metrics import f1_score, precision_score, recall_score

from . import config
from .anomaly import add_features, detect, forest_flags, zscore_flags
from .categories import rule_category
from .categorizer import Categorizer, build_pipeline
from .forecaster import new_model, training_rows
from .generator import MERCHANTS, text_dataset, user_history


def eval_categorizer() -> dict:
    data = text_dataset(12000, seed=99)
    rng = random.Random(3)
    unseen = {m for ms in MERCHANTS.values() for m in rng.sample(ms, max(1, len(ms) // 4))}
    is_unseen = data["merchant"].isin(unseen)
    train = data[~is_unseen].sample(frac=0.8, random_state=1)
    known = data[~is_unseen].drop(train.index)
    new = data[is_unseen]
    c = Categorizer()
    c.pipeline = build_pipeline().fit(train["text"], train["category"])

    def f1(rows, fn):
        return round(f1_score(rows["category"], [fn(t, ty) for t, ty in zip(rows["text"], rows["type"])], average="macro",
                              zero_division=0), 3)

    rules = lambda t, ty: rule_category(t, ty)[0]
    raw = lambda t, ty: c.pipeline.predict([t])[0]
    both = lambda t, ty: c.predict(t, ty, [])["category"]
    return {"metric": "Macro F1", "train_rows": len(train),
            "known_merchants": {"rows": len(known), "keyword_rules": f1(known, rules), "tfidf_logreg": f1(known, raw), "combined": f1(known, both)},
            "unseen_merchants": {"rows": len(new), "keyword_rules": f1(new, rules), "tfidf_logreg": f1(new, raw), "combined": f1(new, both)}}


def eval_forecast(people: int = 120) -> dict:
    split = int(people * 0.75)
    Xtr, ytr, *_ = training_rows(range(1000, 1000 + split))
    Xte, yte, base, scale, cats = training_rows(range(1000 + split, 1000 + people))
    pred = np.clip(new_model().fit(Xtr, ytr).predict(Xte), 0, None) * scale
    actual = yte * scale

    def scores(p):
        big = actual > 200  # MAPE is meaningless when the true value is close to zero
        return {"mae": round(float(np.abs(p - actual).mean()), 1),
                "mape": round(float((np.abs(p - actual)[big] / actual[big]).mean() * 100), 1)}

    per = {c: {"average": round(float(np.abs(base - actual)[cats == c].mean()), 0),
               "xgboost": round(float(np.abs(pred - actual)[cats == c].mean()), 0)} for c in sorted(set(cats))}
    return {"test_rows": len(yte), "average_3_month": scores(base), "xgboost": scores(pred), "mae_per_category": per}


def eval_anomaly(people: int = 30, injected: int = 6) -> dict:
    truth, z_all, f_all, both_all = [], [], [], []
    for s in range(5000, 5000 + people):
        rng = random.Random(s)
        d = user_history(s, 12, date(2026, 11, 30))
        d["id"] = range(len(d))
        bad = set(rng.sample(range(len(d)), injected))
        d["amount"] = [a * rng.uniform(4, 12) if i in bad else a for i, a in zip(d["id"], d["amount"])]
        feats = add_features(d)
        found = {a["id"] for a in detect(d.assign(date=d["date"].astype(str)).to_dict("records"))}
        truth += [i in bad for i in d["id"]]
        z_all += list(zscore_flags(feats))
        f_all += list(forest_flags(feats))
        both_all += [i in found for i in d["id"]]
    s = lambda p: {"precision": round(precision_score(truth, p, zero_division=0), 3), "recall": round(recall_score(truth, p), 3)}
    return {"transactions": len(truth), "injected": int(sum(truth)), "z_score": s(z_all), "isolation_forest": s(f_all),
            "used_in_app": s(both_all)}


def main() -> dict:
    r = {"categorization": eval_categorizer(), "forecasting": eval_forecast(), "anomalies": eval_anomaly()}
    config.REPORT_DIR.mkdir(exist_ok=True)
    (config.REPORT_DIR / "evaluation.json").write_text(json.dumps(r, indent=2))
    c, f, a = r["categorization"], r["forecasting"], r["anomalies"]
    k, u = c["known_merchants"], c["unseen_merchants"]
    lines = [
        "# Model evaluation", "",
        "All numbers below come from synthetic transactions made by `app/generator.py`. No real bank data was used, so expect",
        "real-world results to be lower. The generator also contains the festival-season pattern that the forecast model learns.", "",
        "## Categorization (macro F1, higher is better)", "",
        "| Test set | Rows | Keyword rules (baseline) | TF-IDF + Logistic Regression | Used in the app (rules, then model) |",
        "|---|---|---|---|---|",
        f"| Merchants seen in training | {k['rows']} | {k['keyword_rules']} | {k['tfidf_logreg']} | {k['combined']} |",
        f"| Merchants never seen before | {u['rows']} | {u['keyword_rules']} | {u['tfidf_logreg']} | {u['combined']} |", "",
        "## Next-month forecast (lower is better)", "",
        f"{f['test_rows']} predictions for people the model never saw.", "",
        "| Method | MAE (₹) | MAPE (%) |", "|---|---|---|",
        f"| 3-month average (baseline) | {f['average_3_month']['mae']} | {f['average_3_month']['mape']} |",
        f"| XGBoost | {f['xgboost']['mae']} | {f['xgboost']['mape']} |", "",
        "| Category | Average MAE (₹) | XGBoost MAE (₹) |", "|---|---|---|",
        *[f"| {n} | {v['average']:.0f} | {v['xgboost']:.0f} |" for n, v in f["mae_per_category"].items()], "",
        "## Unusual transactions", "",
        f"{a['injected']} oversized payments (4 to 12 times normal) were hidden among {a['transactions']} transactions.", "",
        "| Method | Precision | Recall |", "|---|---|---|",
        f"| Z-score per category (baseline) | {a['z_score']['precision']} | {a['z_score']['recall']} |",
        f"| Isolation Forest | {a['isolation_forest']['precision']} | {a['isolation_forest']['recall']} |",
        f"| Used in the app (either one, at least 2.5 times normal) | {a['used_in_app']['precision']} | {a['used_in_app']['recall']} |", "",
    ]
    (config.REPORT_DIR / "evaluation.md").write_text("\n".join(lines), encoding="utf-8")
    return r


if __name__ == "__main__":
    print(json.dumps(main(), indent=2))
