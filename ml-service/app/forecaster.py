"""Next-month forecast for each category. The 3-month average is the baseline; XGBoost is used only if it beats it."""
from __future__ import annotations

import json
import math

import numpy as np
from xgboost import XGBRegressor

from . import config
from .categories import EXPENSE
from .generator import monthly_matrix, user_history

MODEL_FILE = "forecaster.json"
META_FILE = "forecaster_meta.json"
MIN_MONTHS = 4


def baseline(values: list[float]) -> float:
    last = values[-3:]
    return float(sum(last) / len(last)) if last else 0.0


def features(values: list[float], month: int, category: str) -> list[float]:
    """Everything is divided by the person's own recent average, so one model works for any income."""
    v = np.asarray(values[-12:], dtype=float)
    scale = v[-6:].mean() or 1.0
    lag = lambda k: v[-k] / scale if len(v) >= k else 1.0
    a = 2 * math.pi * month / 12
    code = EXPENSE.index(category) if category in EXPENSE else -1
    onehot = [1.0 if i == code else 0.0 for i in range(len(EXPENSE))]
    same_month = v[-12] / scale if len(v) >= 12 else 1.0
    return [lag(1), lag(2), lag(3), v[-3:].mean() / scale, v[-6:].std() / scale, float((v[-6:] == 0).mean()),
            same_month, math.sin(a), math.cos(a), float(month), *onehot]


def training_rows(seeds: range, months: int = 24):
    X, y, base, scale, cats = [], [], [], [], []
    for s in seeds:
        mat = monthly_matrix(user_history(s, months))
        for cat in mat.columns:
            vals = mat[cat].tolist()
            for i in range(MIN_MONTHS, len(vals)):
                hist = vals[:i]
                sc = float(np.mean(hist[-6:])) or 1.0
                X.append(features(hist, mat.index[i].month, cat))
                y.append(vals[i] / sc)
                base.append(baseline(hist))
                scale.append(sc)
                cats.append(cat)
    return np.array(X), np.array(y), np.array(base), np.array(scale), np.array(cats)


def new_model() -> XGBRegressor:
    return XGBRegressor(n_estimators=250, max_depth=4, learning_rate=0.04, subsample=0.8, colsample_bytree=0.8,
                        min_child_weight=8, objective="reg:absoluteerror", random_state=7, n_jobs=2)


class Forecaster:
    def __init__(self) -> None:
        self.model: XGBRegressor | None = None
        self.meta: dict = {}

    def load_or_train(self) -> None:
        try:
            self.meta = json.loads((config.MODEL_DIR / META_FILE).read_text())
            m = XGBRegressor()
            m.load_model(config.MODEL_DIR / MODEL_FILE)
            self.model = m
        except Exception:
            self.train()

    def train(self, people: int = 120) -> dict:
        split = int(people * 0.75)
        Xtr, ytr, *_ = training_rows(range(1000, 1000 + split))
        Xte, yte, base, scale, _ = training_rows(range(1000 + split, 1000 + people))
        self.model = new_model().fit(Xtr, ytr)
        actual = yte * scale
        pred = np.clip(self.model.predict(Xte), 0, None) * scale
        mae_model, mae_base = float(np.abs(pred - actual).mean()), float(np.abs(base - actual).mean())
        self.meta = {"version": "fc-xgb-1", "mae_model": round(mae_model, 2), "mae_baseline": round(mae_base, 2),
                     "use_model": mae_model < mae_base, "test_rows": len(yte)}
        config.MODEL_DIR.mkdir(parents=True, exist_ok=True)
        self.model.save_model(config.MODEL_DIR / MODEL_FILE)
        (config.MODEL_DIR / META_FILE).write_text(json.dumps(self.meta, indent=2))
        return self.meta

    def predict(self, category: str, values: list[float], month: int) -> dict:
        base = baseline(values)
        spread = float(np.std(values[-6:])) if len(values) >= 3 else base * 0.3
        method, amount = "average", base
        if len(values) >= MIN_MONTHS and self.model is not None and self.meta.get("use_model") and sum(values[-6:]) > 0:
            sc = float(np.mean(values[-6:])) or 1.0
            raw = float(self.model.predict(np.array([features(values, month, category)]))[0]) * sc
            # Keep the forecast close to what this person really spends.
            amount = min(max(raw, 0.0), max(values[-12:]) * 1.25)
            method = "xgboost"
        return {"amount": round(amount, 2), "low": round(max(0.0, amount - spread), 2), "high": round(amount + spread, 2),
                "method": method, "months_used": len(values)}
