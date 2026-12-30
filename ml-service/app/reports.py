"""Monthly report as PDF and Excel. All totals arrive ready-made from the backend; nothing is recalculated here."""
from __future__ import annotations

import io
from xml.sax.saxutils import escape

from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

from .config import FONT_DIR

INK, TEAL, PALE, LINE = "#17323A", "#0B5563", "#E8F2F2", "#CFDDDD"
pdfmetrics.registerFont(TTFont("Poppins", str(FONT_DIR / "Poppins-Regular.ttf")))
pdfmetrics.registerFont(TTFont("Poppins-Strong", str(FONT_DIR / "Poppins-Bold.ttf")))


def money(x) -> str:
    x = float(x or 0)
    whole, dec = f"{abs(x):.2f}".split(".")
    head, tail = (whole[:-3], whole[-3:]) if len(whole) > 3 else ("", whole)
    while len(head) > 2:
        tail, head = f"{head[-2:]},{tail}", head[:-2]
    return ("-" if x < 0 else "") + "₹" + (f"{head},{tail}" if head else tail) + ("" if dec == "00" else f".{dec}")


def pdf(r: dict) -> bytes:
    buf = io.BytesIO()
    doc = SimpleDocTemplate(buf, pagesize=A4, leftMargin=18 * mm, rightMargin=18 * mm, topMargin=16 * mm, bottomMargin=16 * mm,
                            title=f"Paisa report {r['monthName']}", author="Paisa")
    st = lambda name, **k: ParagraphStyle(name, fontName=k.pop("font", "Poppins"), textColor=colors.HexColor(k.pop("color", INK)), **k)
    h1, h2 = st("h1", font="Poppins-Strong", fontSize=22, leading=28), st("h2", font="Poppins-Strong", fontSize=13, leading=18, spaceBefore=12, spaceAfter=5, keepWithNext=1)
    body, small = st("b", fontSize=9.5, leading=14), st("s", fontSize=8, leading=11, color="#5C7378")
    P = lambda t, s=body: Paragraph(escape(str(t)), s)
    right, small_right = st("r", fontSize=9.5, leading=14, alignment=2), st("sr", fontSize=8, leading=11, color="#5C7378", alignment=2)
    width = doc.width

    def grid(head, rows, cols):
        t = Table([[P(h, small_right if h in ("Amount", "Budget", "Spent", "Used") else small) for h in head]] + rows, colWidths=[width * c for c in cols], repeatRows=1)
        t.setStyle(TableStyle([("LINEBELOW", (0, 0), (-1, -1), 0.5, colors.HexColor(LINE)), ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor(PALE)),
                               ("VALIGN", (0, 0), (-1, -1), "MIDDLE"), ("TOPPADDING", (0, 0), (-1, -1), 4), ("BOTTOMPADDING", (0, 0), (-1, -1), 4)]))
        return t

    big = st("big", font="Poppins-Strong", fontSize=15, leading=20)
    tiles = Table([[P("Money in", small), P("Money out", small), P("Saved", small)],
                   [P(money(r["income"]), big), P(money(r["expense"]), big), P(money(r["net"]), big)]], colWidths=[width / 3] * 3)
    tiles.setStyle(TableStyle([("BACKGROUND", (0, 0), (-1, -1), colors.HexColor(PALE)), ("LEFTPADDING", (0, 0), (-1, -1), 10),
                               ("TOPPADDING", (0, 0), (-1, 0), 8), ("BOTTOMPADDING", (0, 1), (-1, 1), 10)]))
    flow = [P(f"{r['monthName']}", h1), P(f"Money report for {r['userName']}", body), Spacer(1, 10), tiles]
    if r.get("insights"):
        flow += [P("What stood out", h2)] + [P("•  " + i, body) for i in r["insights"]]
    if r.get("categories"):
        flow += [P("Spending by category", h2),
                 grid(["Category", "Share", "Amount"], [[P(c["name"]), P(f"{c['share']:.0f}%"), P(money(c["amount"]), right)] for c in r["categories"]], [.5, .2, .3])]
    if r.get("budgets"):
        flow += [P("Budgets", h2),
                 grid(["Category", "Budget", "Spent", "Used"], [[P(b["name"]), P(money(b["limit"]), right), P(money(b["spent"]), right), P(f"{b['percent']}%", right)] for b in r["budgets"]], [.4, .22, .22, .16])]
    if r.get("transactions"):
        flow += [P("Transactions", h2),
                 grid(["Date", "Paid to or received from", "Category", "Amount"],
                      [[P(t["date"]), P(t["merchant"] or t["note"] or "-"), P(t["category"]), P(("+" if t["type"] == "INCOME" else "") + money(t["amount"]), right)] for t in r["transactions"]],
                      [.16, .4, .24, .2])]
    flow += [Spacer(1, 12), P("Made with Paisa. This report is information about your own records, not financial advice.", small)]

    def footer(c, d):
        c.setFont("Poppins", 8)
        c.setFillColor(colors.HexColor("#5C7378"))
        c.drawRightString(A4[0] - 18 * mm, 9 * mm, f"Page {d.page}")

    doc.build(flow, onFirstPage=footer, onLaterPages=footer)
    return buf.getvalue()


def xlsx(r: dict) -> bytes:
    wb = Workbook()
    fmt = '"₹"#,##0.00'
    strong, head_fill = Font(bold=True, color="FFFFFF"), PatternFill("solid", fgColor=TEAL[1:])

    def sheet(title, head, rows, money_cols, first=False):
        ws = wb.active if first else wb.create_sheet()
        ws.title = title
        ws.append(head)
        for c in ws[1]:
            c.font, c.fill, c.alignment = strong, head_fill, Alignment(vertical="center")
        for row in rows:
            # A leading = + - @ in a bank narration must stay text and never run as a formula.
            ws.append(["'" + v if isinstance(v, str) and v[:1] in "=+-@" else v for v in row])
        for row in ws.iter_rows(min_row=2):
            for i in money_cols:
                row[i].number_format = fmt
        for i in range(1, len(head) + 1):
            longest = max(len(str(ws.cell(k, i).value or "")) for k in range(1, ws.max_row + 1))
            ws.column_dimensions[get_column_letter(i)].width = min(48, max(12, longest + 4))
        ws.freeze_panes = "A2"
        return ws

    n = lambda x: float(x or 0)
    sheet("Summary", ["Item", "Amount"], [["Month", r["monthName"]], ["Money in", n(r["income"])], ["Money out", n(r["expense"])], ["Saved", n(r["net"])]], [1], True)
    sheet("Categories", ["Category", "Amount", "Share %"], [[c["name"], n(c["amount"]), round(c["share"], 1)] for c in r.get("categories", [])], [1])
    sheet("Budgets", ["Category", "Budget", "Spent", "Used %"], [[b["name"], n(b["limit"]), n(b["spent"]), b["percent"]] for b in r.get("budgets", [])], [1, 2])
    ws = sheet("Transactions", ["Date", "Type", "Paid to or received from", "Category", "Account", "Amount", "Note"],
               [[t["date"], t["type"].title(), t["merchant"] or "", t["category"], t["account"], n(t["amount"]), t["note"] or ""] for t in r.get("transactions", [])], [5])
    ws.auto_filter.ref = ws.dimensions
    buf = io.BytesIO()
    wb.save(buf)
    return buf.getvalue()
