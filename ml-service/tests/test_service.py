import io
from datetime import date

import pytest
from fastapi.testclient import TestClient
from PIL import Image, ImageDraw, ImageFont
from reportlab.pdfgen import canvas

from app import config, statements
from app.anomaly import detect, rupees
from app.categories import normalise, rule_category
from app.config import FONT_DIR
from app.main import app

KEY = {"X-Paisa-Key": config.INTERNAL_KEY}


@pytest.fixture(scope="session")
def client():
    with TestClient(app) as c:
        yield c


def test_key_is_required(client):
    assert client.post("/categorize", json={"items": []}).status_code == 401
    assert client.get("/health").status_code == 200


def test_normalise_drops_bank_noise():
    assert normalise("UPI/DR/451236789012/SWIGGY/YESB/pay@ybl") == "swiggy pay"


def test_whole_word_keywords():
    assert rule_category("Coca Cola")[1] is False  # "ola" must not match inside "Cola"
    assert rule_category("OLA CABS")[0] == "Transport"


def test_categorize_and_learn(client):
    item = {"text": "SHARMA TRADERS", "type": "EXPENSE"}
    learned = client.post("/categorize", headers=KEY, json={"items": [item], "corrections": [{"text": "Sharma Traders", "category": "Groceries"}]}).json()
    assert learned["results"][0] == {"category": "Groceries", "confidence": 0.99, "source": "learned"}
    r = client.post("/categorize", headers=KEY, json={"items": [{"text": "UPI/DR/123456789012/ZOMATO/HDFC"}, {"text": "TCS SALARY", "type": "INCOME"}]}).json()
    assert [x["category"] for x in r["results"]] == ["Food & Dining", "Salary"]


def test_income_never_gets_an_expense_category(client):
    r = client.post("/categorize", headers=KEY, json={"items": [{"text": "Swiggy", "type": "INCOME"}]}).json()
    assert r["results"][0]["category"] in ("Salary", "Freelance", "Interest", "Refunds", "Other Income")


def test_forecast_falls_back_to_average(client):
    body = {"month": 12, "series": [{"category": "Fuel", "values": [1000, 2000]}, {"category": "Rent", "values": [12000] * 8}]}
    a, b = client.post("/forecast", headers=KEY, json=body).json()["results"]
    assert a["method"] == "average" and a["amount"] == 1500
    assert 10800 <= b["amount"] <= 13200


def test_anomaly_gives_a_reason():
    rows = [{"id": i, "category": "Food & Dining", "merchant": "Swiggy", "amount": 250 + i * 5, "date": "2026-11-01"} for i in range(20)]
    rows.append({"id": 99, "category": "Food & Dining", "merchant": "Taj", "amount": 9000, "date": "2026-11-20"})
    found = detect(rows)
    assert [f["id"] for f in found] == [99]
    assert "₹9,000" in found[0]["reason"] and "not paid this merchant before" in found[0]["reason"]


def test_rupees_uses_indian_commas():
    assert rupees(1234567) == "₹12,34,567" and rupees(950) == "₹950"


CSV = """HDFC BANK Ltd.
Account No : 50100123456789
Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
01/11/26,NEFT-SALARY CREDIT-ACME,000001,01/11/26,,"52,000.00","92,000.00"
03/11/26,UPI/DR/451236789012/SWIGGY/YESB/swiggy@ybl,000002,03/11/26,340.00,,"91,660.00"
"""


def test_hdfc_style_csv():
    rows = statements.parse("nov.csv", CSV.encode())
    assert [(r["date"], r["type"], r["amount"]) for r in rows] == [("2026-11-01", "INCOME", 52000.0), ("2026-11-03", "EXPENSE", 340.0)]
    assert rows[1]["merchant"] == "Swiggy" and "451236789012" not in rows[1]["note"]


@pytest.mark.parametrize("text,name", [
    ("UPI/DR/451236789012/UBER/YESB/uber@ybl", "Uber"),
    ("UPI-SWIGGY-swiggy12@okaxis-123456789012", "Swiggy"),
    ("UPI/zomato.42@hdfcbank/Payment/HDFC BANK/123456789012", "Zomato"),
    ("NEFT-HDFC0001234-ACME LTD-123", "Acme Ltd"),
    ("POS 4321XXXX9876 DMART PUNE", "Dmart Pune"),
])
def test_merchant_names(text, name):
    assert statements.merchant_from(text) == name


def test_amount_with_type_column():
    csv = "Txn Date,Description,Amount,Dr/Cr\n05-Nov-2026,DMART PUNE,1250.50,DR\n06-Nov-2026,Refund Amazon,499,CR\n"
    assert [(r["type"], r["amount"]) for r in statements.parse("a.csv", csv.encode())] == [("EXPENSE", 1250.5), ("INCOME", 499.0)]


def test_signed_amount():
    csv = "Date,Description,Amount\n2026-11-05,DMART,-1250.50\n2026-11-06,Salary,40000\n"
    rows = statements.parse("a.csv", csv.encode())
    assert [(r["date"], r["type"]) for r in rows] == [("2026-11-05", "EXPENSE"), ("2026-11-06", "INCOME")]


def test_pdf_without_table_lines():
    buf = io.BytesIO()
    c = canvas.Canvas(buf)
    for i, line in enumerate(["Statement of account", "Opening Balance 10,000.00", "02/11/2026 UPI/DR/ZOMATO/HDFC 450.00 9,550.00", "05/11/2026 NEFT ACME 5,000.00 14,550.00"]):
        c.drawString(50, 780 - i * 20, line)
    c.save()
    rows = statements.parse("s.pdf", buf.getvalue())
    assert [(r["type"], r["amount"]) for r in rows] == [("EXPENSE", 450.0), ("INCOME", 5000.0)]


def test_bad_file_message(client):
    r = client.post("/statement", headers=KEY, files={"file": ("x.csv", b"hello,world\n1,2\n")})
    assert r.status_code == 422 and "date" in r.json()["detail"]


def test_receipt_photo(client):
    img = Image.new("RGB", (620, 520), "white")
    d, f = ImageDraw.Draw(img), ImageFont.truetype(str(FONT_DIR / "Poppins-Regular.ttf"), 26)
    for i, (l, r) in enumerate([("SHREE KIRANA STORE", ""), ("Kothrud, Pune", ""), ("Date: 14/11/2026", ""), ("Rice 5kg", "420.00"), ("Milk 2L", "130.00"),
                                ("Sub Total", "550.00"), ("GST 5%", "27.50"), ("Grand Total", "577.50")]):
        d.text((40, 30 + i * 52), l, fill="black", font=f)
        d.text((460, 30 + i * 52), r, fill="black", font=f)
    b = io.BytesIO()
    img.save(b, "PNG")
    r = client.post("/receipt", headers=KEY, files={"file": ("r.png", b.getvalue(), "image/png")}).json()
    assert r["amount"] == 577.5 and r["date"] == "2026-11-14" and "Kirana" in r["merchant"] and r["category"] == "Groceries"


REPORT = {"userName": "Asha", "monthName": "November 2026", "income": 52000, "expense": 31250.5, "net": 20749.5, "insights": ["Food went up by ₹900."],
          "categories": [{"name": "Rent", "amount": 12000, "share": 38.4}], "budgets": [{"name": "Rent", "limit": 12000, "spent": 12000, "percent": 100}],
          "transactions": [{"date": "2026-11-03", "merchant": "=1+1", "note": None, "category": "Rent", "account": "HDFC", "amount": 12000, "type": "EXPENSE"}]}


def test_reports(client):
    assert client.post("/report/pdf", headers=KEY, json=REPORT).content[:4] == b"%PDF"
    from openpyxl import load_workbook
    wb = load_workbook(io.BytesIO(client.post("/report/xlsx", headers=KEY, json=REPORT).content))
    assert wb.sheetnames == ["Summary", "Categories", "Budgets", "Transactions"]
    assert wb["Transactions"]["C2"].value == "'=1+1"
