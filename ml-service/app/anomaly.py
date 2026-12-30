"""Finds spending that looks unusual for this person, and says why in plain words."""
from __future__ import annotations

import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest

MIN_IN_CATEGORY = 6


def rupees(x: float) -> str:
    n = f"{abs(round(x)):d}"
    head, tail = (n[:-3], n[-3:]) if len(n) > 3 else ("", n)
    while len(head) > 2:
        tail, head = f"{head[-2:]},{tail}", head[:-2]
    return "₹" + (f"{head},{tail}" if head else tail)


def add_features(df: pd.DataFrame) -> pd.DataFrame:
    d = df.copy()
    d["log"] = np.log1p(d["amount"].astype(float))
    g = d.groupby("category")["log"]
    d["n"] = g.transform("count")
    med = g.transform("median")
    d["typical"] = np.expm1(med)
    mad = (d["log"] - med).abs().groupby(d["category"]).transform("median")
    # 0.18 stops fixed payments such as rent from being flagged for a tiny change.
    d["z"] = (d["log"] - med) / np.maximum(1.4826 * mad, 0.18)
    mg = d.groupby(d["merchant"].fillna("").str.lower())["log"]
    d["mz"] = (d["log"] - mg.transform("median")) / 0.35
    d["new_merchant"] = (mg.transform("count") == 1).astype(float)
    return d


def zscore_flags(d: pd.DataFrame, limit: float = 3.5) -> np.ndarray:
    return ((d["z"] > limit) & (d["n"] >= MIN_IN_CATEGORY)).to_numpy()


def forest_scores(d: pd.DataFrame) -> np.ndarray:
    X = d[["z", "mz", "new_merchant"]].clip(-8, 12).to_numpy()
    forest = IsolationForest(n_estimators=200, contamination="auto", random_state=7).fit(X)
    return -forest.score_samples(X)


def forest_flags(d: pd.DataFrame, limit: float = 0.68) -> np.ndarray:
    if len(d) < 40:
        return np.zeros(len(d), dtype=bool)
    return (forest_scores(d) > limit) & (d["z"] > 2.0).to_numpy() & (d["n"] >= MIN_IN_CATEGORY).to_numpy()


def detect(rows: list[dict]) -> list[dict]:
    if not rows:
        return []
    d = add_features(pd.DataFrame(rows))
    z = zscore_flags(d)
    f = forest_flags(d)
    out = []
    for i, r in enumerate(d.itertuples()):
        if not (z[i] or f[i]):
            continue
        times = r.amount / max(r.typical, 1)
        if times < 2.5:
            continue
        reason = f"{rupees(r.amount)} is about {times:.0f} times your usual {rupees(r.typical)} for {r.category}."
        if r.new_merchant:
            reason += " You have not paid this merchant before."
        out.append({"id": r.id, "score": round(float(min(1.0, r.z / 10)), 3), "reason": reason,
                    "method": "both" if z[i] and f[i] else ("zscore" if z[i] else "isolation_forest")})
    return sorted(out, key=lambda a: -a["score"])
