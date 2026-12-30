"""Receipt reading with RapidOCR (PaddleOCR models that run on the CPU, installed by pip)."""
from __future__ import annotations

import io
import re
from functools import lru_cache

import numpy as np
from PIL import Image, ImageOps

from .statements import to_date

TOTAL = re.compile(r"(?i)\b(grand\s*total|net\s*(?:amount|payable|total)|amount\s*(?:payable|paid|due)|total\s*(?:amount|payable|due)?|bill\s*amount)\b")
NOT_TOTAL = re.compile(r"(?i)sub\s*-?\s*total|total\s*(?:qty|items?|tax|gst|discount|savings?)")
NUM = re.compile(r"(?<![\w.])(?:₹|rs\.?|inr)?\s*(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?![\w%])", re.I)
DATE = re.compile(r"\b(\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{4}-\d{2}-\d{2}|\d{1,2}[ -][A-Za-z]{3,9}[ ,-]+\d{2,4})\b")


@lru_cache(maxsize=1)
def engine():
    from rapidocr import RapidOCR
    return RapidOCR()


def read_lines(data: bytes) -> list[str]:
    img = ImageOps.exif_transpose(Image.open(io.BytesIO(data))).convert("RGB")
    img.thumbnail((1800, 1800))
    res = engine()(np.array(img)[:, :, ::-1])
    if res is None or res.txts is None:
        return []
    items = [(float(b[:, 1].mean()), float(b[:, 0].min()), float(np.ptp(b[:, 1])), t) for b, t in zip(np.asarray(res.boxes), res.txts)]
    items.sort()
    lines: list[list] = []
    for y, x, h, t in items:  # join pieces that sit on the same printed line
        if lines and abs(lines[-1][0] - y) < max(h, 8) * 0.55:
            lines[-1][1].append((x, t))
        else:
            lines.append([y, [(x, t)]])
    return ["  ".join(t for _, t in sorted(parts)) for _, parts in lines]


def _numbers(line: str) -> list[float]:
    clean = DATE.sub(" ", line)
    return [float(m.group(1).replace(",", "")) for m in NUM.finditer(clean)]


def understand(lines: list[str]) -> dict:
    total = None
    best = -1
    for i, line in enumerate(lines):
        m = TOTAL.search(line)
        if not m or NOT_TOTAL.search(line):
            continue
        nums = _numbers(line) or (_numbers(lines[i + 1]) if i + 1 < len(lines) else [])
        rank = 2 if re.search(r"(?i)grand|net|payable|paid|due", m.group(1)) else 1
        if nums and rank >= best:
            total, best = max(nums), rank
    if total is None:
        decimals = [float(x.replace(",", "")) for line in lines for x in re.findall(r"\d[\d,]*\.\d{2}\b", line)]
        total = max(decimals) if decimals else None
    day = None
    for line in lines:
        m = DATE.search(line)
        if m and (day := to_date(m.group(1))):
            break
    merchant = next((l.strip() for l in lines[:6]
                     if len(re.sub(r"[^A-Za-z]", "", l)) >= 4 and not re.search(r"(?i)invoice|receipt|gstin|phone|tel|bill\s*no|welcome|road|www", l)), None)
    return {"amount": total, "date": day, "merchant": merchant.title()[:60] if merchant else None, "lines": lines[:60]}
