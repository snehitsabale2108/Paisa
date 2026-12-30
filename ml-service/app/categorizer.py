"""Transaction categorization: your own corrections first, then keyword rules, then TF-IDF with Logistic Regression."""
from __future__ import annotations

import json
from datetime import datetime
from difflib import SequenceMatcher

import joblib
import pandas as pd
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import FeatureUnion, Pipeline
from sklearn.feature_extraction.text import TfidfVectorizer

from . import config
from .categories import EXPENSE, INCOME, normalise, rule_category
from .generator import text_dataset

MODEL_FILE = "categorizer.joblib"
META_FILE = "categorizer.json"
MIN_CONFIDENCE = 0.5


def build_pipeline() -> Pipeline:
    features = FeatureUnion([
        ("words", TfidfVectorizer(preprocessor=normalise, ngram_range=(1, 2), sublinear_tf=True)),
        ("letters", TfidfVectorizer(preprocessor=normalise, analyzer="char_wb", ngram_range=(3, 5), min_df=2, sublinear_tf=True)),
    ])
    return Pipeline([("features", features), ("model", LogisticRegression(max_iter=2000, class_weight="balanced"))])


class Categorizer:
    def __init__(self) -> None:
        self.pipeline: Pipeline | None = None
        self.meta: dict = {}

    def load_or_train(self) -> None:
        path = config.MODEL_DIR / MODEL_FILE
        try:
            self.pipeline = joblib.load(path)
            self.meta = json.loads((config.MODEL_DIR / META_FILE).read_text())
        except Exception:  # missing, or saved by a different scikit-learn version
            self.train()

    def train(self, feedback: list[dict] | None = None) -> dict:
        data = text_dataset()[["text", "category"]]
        known = set(EXPENSE + INCOME)
        extra = [f for f in (feedback or []) if f["category"] in known and normalise(f["text"])]
        if extra:
            # A real correction counts for more than one made-up row.
            data = pd.concat([data, pd.DataFrame(extra * 15)[["text", "category"]]], ignore_index=True)
        self.pipeline = build_pipeline().fit(data["text"], data["category"])
        self.meta = {
            "version": datetime.now().strftime("cat-%Y%m%d-%H%M%S"),
            "trained_at": datetime.now().isoformat(timespec="seconds"),
            "rows": len(data), "corrections_used": len(extra),
        }
        config.MODEL_DIR.mkdir(parents=True, exist_ok=True)
        joblib.dump(self.pipeline, config.MODEL_DIR / MODEL_FILE)
        (config.MODEL_DIR / META_FILE).write_text(json.dumps(self.meta, indent=2))
        return self.meta

    @staticmethod
    def _from_corrections(text: str, corrections: list[dict]) -> str | None:
        t = normalise(text)
        if not t:
            return None
        for c in reversed(corrections):  # newest last, so it wins
            k = normalise(c["text"])
            if k and (k == t or (len(k) >= 4 and f" {k} " in f" {t} ") or SequenceMatcher(None, k, t).ratio() > 0.9):
                return c["category"]
        return None

    def predict(self, text: str, txn_type: str, corrections: list[dict]) -> dict:
        learned = self._from_corrections(text, corrections)
        if learned:
            return {"category": learned, "confidence": 0.99, "source": "learned"}
        cat, hit = rule_category(text, txn_type)
        if hit:
            return {"category": cat, "confidence": 0.95, "source": "rule"}
        fallback = "Other Income" if txn_type == "INCOME" else "Other"
        if not normalise(text) or self.pipeline is None:
            return {"category": fallback, "confidence": 0.0, "source": "none"}
        allowed = INCOME if txn_type == "INCOME" else EXPENSE
        probs = dict(zip(self.pipeline.classes_, self.pipeline.predict_proba([text])[0]))
        scores = {c: probs.get(c, 0.0) for c in allowed}
        total = sum(scores.values()) or 1.0
        best = max(scores, key=scores.get)
        conf = scores[best] / total
        if conf < MIN_CONFIDENCE:
            return {"category": fallback, "confidence": round(conf, 3), "source": "unsure"}
        return {"category": best, "confidence": round(conf, 3), "source": "model"}
