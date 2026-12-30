"""Paisa ML service. Only the Spring Boot backend talks to it; it must never be opened to the internet."""
from __future__ import annotations

import json
import logging
import secrets
from contextlib import asynccontextmanager
from typing import Any, Literal

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, UploadFile
from fastapi.responses import Response
from pydantic import BaseModel, Field

from . import anomaly, config, ocr, reports, statements
from .categorizer import Categorizer
from .forecaster import Forecaster

log = logging.getLogger("paisa.ml")
categorizer, forecaster = Categorizer(), Forecaster()


@asynccontextmanager
async def lifespan(_: FastAPI):
    categorizer.load_or_train()
    forecaster.load_or_train()
    log.info("Models are ready")
    yield


def check_key(x_paisa_key: str = Header(default="")) -> None:
    if not secrets.compare_digest(x_paisa_key.encode(), config.INTERNAL_KEY.encode()):
        raise HTTPException(401, "Wrong or missing internal key")


app = FastAPI(title="Paisa ML service", version="1.0", lifespan=lifespan)
private = [Depends(check_key)]
TxnType = Literal["INCOME", "EXPENSE"]


class Correction(BaseModel):
    text: str
    category: str


class CategorizeItem(BaseModel):
    text: str
    type: TxnType = "EXPENSE"


class CategorizeRequest(BaseModel):
    items: list[CategorizeItem] = Field(max_length=5000)
    corrections: list[Correction] = []


class Series(BaseModel):
    category: str
    values: list[float]


class ForecastRequest(BaseModel):
    month: int = Field(ge=1, le=12, description="The month being predicted")
    series: list[Series]


class AnomalyRow(BaseModel):
    id: int
    category: str
    merchant: str | None = None
    amount: float
    date: str


class AnomalyRequest(BaseModel):
    transactions: list[AnomalyRow]


class RetrainRequest(BaseModel):
    corrections: list[Correction] = []


@app.get("/health")
def health():
    return {"status": "ok", "categorizer": categorizer.meta.get("version"), "forecaster": forecaster.meta.get("version")}


@app.post("/categorize", dependencies=private)
def categorize(req: CategorizeRequest):
    corrections = [c.model_dump() for c in req.corrections]
    return {"version": categorizer.meta.get("version"), "results": [categorizer.predict(i.text, i.type, corrections) for i in req.items]}


@app.post("/forecast", dependencies=private)
def forecast(req: ForecastRequest):
    return {"version": forecaster.meta.get("version"),
            "results": [{"category": s.category, **forecaster.predict(s.category, s.values, req.month)} for s in req.series]}


@app.post("/anomaly", dependencies=private)
def find_anomalies(req: AnomalyRequest):
    return {"results": anomaly.detect([t.model_dump() for t in req.transactions])}


@app.post("/retrain", dependencies=private)
def retrain(req: RetrainRequest):
    return {"categorizer": categorizer.train([c.model_dump() for c in req.corrections]), "forecaster": forecaster.train()}


@app.get("/metrics", dependencies=private)
def metrics():
    path = config.REPORT_DIR / "evaluation.json"
    return {"categorizer": categorizer.meta, "forecaster": forecaster.meta,
            "evaluation": json.loads(path.read_text()) if path.exists() else None}


async def _read(file: UploadFile) -> bytes:
    data = await file.read(config.MAX_FILE_BYTES + 1)
    if len(data) > config.MAX_FILE_BYTES:
        raise HTTPException(422, "The file is larger than 10 MB.")
    return data


@app.post("/statement", dependencies=private)
async def statement(file: UploadFile = File(...), password: str = Form(default="")):
    try:
        return {"rows": statements.parse(file.filename or "", await _read(file), password)}
    except statements.StatementError as e:
        raise HTTPException(422, str(e)) from e


@app.post("/receipt", dependencies=private)
async def receipt(file: UploadFile = File(...)):
    data = await _read(file)
    try:
        lines = ocr.read_lines(data)
    except Exception as e:
        log.exception("Receipt could not be read")
        raise HTTPException(422, "This photo could not be read. Try a sharper picture in good light.") from e
    found = ocr.understand(lines)
    guess = categorizer.predict(found["merchant"] or " ".join(lines[:4]), "EXPENSE", [])
    return {**found, "category": guess["category"]}


@app.post("/report/{kind}", dependencies=private)
def report(kind: Literal["pdf", "xlsx"], body: dict[str, Any]):
    if kind == "pdf":
        return Response(reports.pdf(body), media_type="application/pdf")
    return Response(reports.xlsx(body), media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
