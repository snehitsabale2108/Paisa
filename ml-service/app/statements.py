"""Reads Indian bank statements (CSV, Excel, PDF) whatever the bank calls its columns."""
from __future__ import annotations

import io
import re

import pandas as pd
import pdfplumber
from dateutil import parser as dates

DATE_KEYS = ("date", "txn date", "value date", "transaction date", "tran date")
TEXT_KEYS = ("narration", "description", "particulars", "details", "remarks", "transaction details", "merchant")
DEBIT_KEYS = ("withdrawal", "debit", "paid out", "money out")
CREDIT_KEYS = ("deposit", "credit", "paid in", "money in")
AMOUNT_KEYS = ("amount",)
TYPE_KEYS = ("dr/cr", "cr/dr", "type", "debit/credit", "dr / cr", "cr / dr")
BALANCE_KEYS = ("balance",)

DATE_START = re.compile(r"^\s*(?:\d+\s+)?(\d{1,2}[-/. ](?:\d{1,2}|[A-Za-z]{3,9})[-/. ,]+\d{2,4})\b")
MONEY = re.compile(r"(?<![\w/.-])(\d{1,3}(?:,\d{2,3})*(?:\.\d{1,2})|\d+\.\d{2})(?:\s*\(?(Dr|Cr)\.?\)?)?(?![\w/-])", re.I)


class StatementError(ValueError):
    """A problem the person can fix. The message is shown to them as it is."""


def to_amount(v) -> float | None:
    if v is None or (isinstance(v, float) and pd.isna(v)):
        return None
    s = re.sub(r"[₹,\s]|INR|Rs\.?", "", str(v), flags=re.I)
    s = re.sub(r"(?i)\(?(dr|cr)\)?\.?$", "", s)
    if s.startswith("(") and s.endswith(")"):
        s = "-" + s[1:-1]
    try:
        return float(s)
    except ValueError:
        return None


def to_date(v) -> str | None:
    if v is None or (isinstance(v, float) and pd.isna(v)):
        return None
    if hasattr(v, "strftime"):
        return v.strftime("%Y-%m-%d")
    s = str(v).strip()
    if not re.search(r"\d", s) or len(s) < 6:
        return None
    try:
        iso = re.match(r"\d{4}-\d{2}-\d{2}", s)
        d = dates.parse(s, dayfirst=not iso)
        return d.strftime("%Y-%m-%d") if 2000 <= d.year <= 2100 else None
    except (ValueError, OverflowError):
        return None


def clean_text(s) -> str:
    t = re.sub(r"\s+", " ", "" if s is None or (isinstance(s, float) and pd.isna(s)) else str(s)).strip()
    # Hide long numbers such as account and reference numbers.
    return re.sub(r"\d{9,}", lambda m: "XXXX" + m.group()[-4:], t)[:250]


def merchant_from(text: str) -> str:
    """'UPI/DR/4123/SWIGGY/YESB/swiggy@ybl' becomes 'Swiggy'. The name comes before the bank code, so the first real part wins."""
    parts = [p.strip() for p in re.split(r"[/|]|(?<=\w)-(?=\w)|\s-\s", text) if p.strip()]
    skip = re.compile(r"^(upi|neft|imps|rtgs|mmt|pos|dr|cr|ach|nach|ecs|p2m|p2a|p2p|payment.*|[x\d]+|[a-z]{4}0\w{6})$", re.I)
    if len(parts) > 1 and re.match(r"(?i)^(upi|neft|imps|rtgs|ach|nach|mmt)$", parts[0]):
        name = next((p for p in parts[1:] if not skip.match(p)), None)
        if name and "@" in name:
            name = re.sub(r"[\d._-]+", " ", name.split("@")[0]).strip()
        if name:
            return name.title()[:60]
    t = re.sub(r"(?i)^(pos|upi|neft|imps|ecom)\b", "", text)
    t = re.sub(r"\b[\dXx*]{4,}\b", " ", t)
    return re.sub(r"\s+", " ", t).strip(" -/").title()[:60] or "Unknown"


def _find(cols: list[str], keys) -> int | None:
    for k in keys:
        for i, c in enumerate(cols):
            if c == k:
                return i
    for k in keys:
        for i, c in enumerate(cols):
            if k in c:
                return i
    return None


def from_table(rows: list[list]) -> list[dict]:
    header, start = None, 0
    for i, row in enumerate(rows[:60]):
        cols = [re.sub(r"\s+", " ", str(c or "")).strip().lower() for c in row]
        has_money = _find(cols, DEBIT_KEYS + CREDIT_KEYS + AMOUNT_KEYS) is not None
        if _find(cols, DATE_KEYS) is not None and _find(cols, TEXT_KEYS) is not None and has_money:
            header, start = cols, i + 1
            break
    if header is None:
        return []
    typ = _find(header, TYPE_KEYS)
    masked = ["" if i == typ else c for i, c in enumerate(header)]
    di, ti = _find(header, DATE_KEYS), _find(header, TEXT_KEYS)
    deb, cre = _find(masked, DEBIT_KEYS), _find(masked, CREDIT_KEYS)
    amt = _find(masked, AMOUNT_KEYS) if deb is None or cre is None else None
    out: list[dict] = []
    for row in rows[start:]:
        cell = lambda i: row[i] if i is not None and i < len(row) else None
        d = to_date(cell(di))
        text = clean_text(cell(ti))
        if d is None:
            # Some banks wrap a long narration on to the next line.
            if out and text and not any(to_amount(cell(i)) for i in (deb, cre, amt)):
                out[-1]["note"] = (out[-1]["note"] + " " + text)[:250]
            continue
        kind, value = None, None
        if amt is not None:
            value = to_amount(cell(amt))
            mark = f"{cell(typ) or ''} {cell(amt) or ''}".lower()
            if value is not None:
                credit = bool(re.search(r"\bcr\b|cr$|credit|income", mark.strip())) or (typ is None and "dr" not in mark and value > 0
                                                                                       and any((to_amount(r[amt]) or 0) < 0 for r in rows[start:] if amt < len(r)))
                kind = "INCOME" if credit else "EXPENSE"
        else:
            w, p = to_amount(cell(deb)), to_amount(cell(cre))
            if w:
                kind, value = "EXPENSE", w
            elif p:
                kind, value = "INCOME", p
        if not value:
            continue
        out.append({"date": d, "note": text, "merchant": merchant_from(text), "amount": round(abs(value), 2), "type": kind})
    return out


def from_lines(lines: list[str]) -> list[dict]:
    """For PDFs without table lines: date first, amount and balance last."""
    out, last_balance = [], None
    for line in lines:
        opening = re.search(r"(?i)(opening balance|brought forward|b/f)", line)
        nums = [(to_amount(m.group(1)), (m.group(2) or "").lower(), m.start()) for m in MONEY.finditer(line)]
        if opening and nums:
            last_balance = nums[-1][0]
            continue
        m = DATE_START.match(line)
        if not m or not nums:
            continue
        d = to_date(m.group(1))
        if not d:
            continue
        money = [n for n in nums if n[2] >= m.end()]
        if not money:
            continue
        text = clean_text(re.sub(r"^\s*\d{1,2}[-/. ](?:\d{1,2}|[A-Za-z]{3,9})[-/. ,]+\d{2,4}\s+", "", line[m.end():money[0][2]]))
        balance = money[-1][0] if len(money) > 1 else None
        value, mark = money[0][0], money[0][1]
        if mark in ("dr", "cr"):
            kind = "INCOME" if mark == "cr" else "EXPENSE"
        elif balance is not None and last_balance is not None:
            kind = "INCOME" if balance > last_balance else "EXPENSE"
        else:
            kind = "INCOME" if re.search(r"(?i)\bcr\b|salary|credit|refund|interest", text) else "EXPENSE"
        last_balance = balance if balance is not None else last_balance
        if value:
            out.append({"date": d, "note": text, "merchant": merchant_from(text), "amount": round(value, 2), "type": kind})
    return out


def _from_pdf(data: bytes, password: str | None) -> list[dict]:
    try:
        pdf = pdfplumber.open(io.BytesIO(data), password=password or "")
    except Exception as e:
        if "password" in (type(e).__name__ + repr(e)).lower() or "PDFPasswordIncorrect" in repr(e):
            raise StatementError("This PDF is locked. Enter its password and try again.") from e
        raise StatementError("This PDF could not be opened. Download it again from your bank and retry.") from e
    with pdf:
        rows, lines = [], []
        for page in pdf.pages[:60]:
            for t in page.extract_tables():
                rows += t
            lines += (page.extract_text() or "").splitlines()
    return from_table(rows) or from_lines(lines)


def parse(filename: str, data: bytes, password: str | None = None) -> list[dict]:
    ext = filename.lower().rsplit(".", 1)[-1]
    if ext == "pdf":
        out = _from_pdf(data, password)
    elif ext in ("xls", "xlsx"):
        try:
            out = from_table(pd.read_excel(io.BytesIO(data), header=None, dtype=object).values.tolist())
        except Exception as e:
            raise StatementError("This Excel file could not be read. Save it as CSV and try again.") from e
    elif ext in ("csv", "txt"):
        text = data.decode("utf-8-sig", errors="replace")
        import csv
        delim = max([",", ";", "\t", "|"], key=text[:4000].count)
        out = from_table(list(csv.reader(io.StringIO(text), delimiter=delim)))
    else:
        raise StatementError("Use a CSV, Excel or PDF statement.")
    if not out:
        raise StatementError("No transactions were found. The file needs a date, a description and an amount column.")
    return out
