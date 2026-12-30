"""Category names shared with the backend, and the keyword rules used as the baseline."""
import re

EXPENSE = [
    "Food & Dining", "Groceries", "Transport", "Fuel", "Shopping", "Bills & Utilities",
    "Rent", "Entertainment", "Health", "Education", "Travel", "Subscriptions",
    "Personal Care", "Loan & EMI", "Gifts & Donations", "Other",
]
INCOME = ["Salary", "Freelance", "Interest", "Refunds", "Other Income"]

KEYWORDS: dict[str, list[str]] = {
    "Food & Dining": ["swiggy", "zomato", "restaurant", "cafe", "dominos", "pizza", "kfc", "mcdonald",
                      "starbucks", "biryani", "burger", "food", "dhaba", "chai", "bakery", "eatery", "dinner",
                      "lunch", "breakfast", "misal", "coffee", "tea"],
    "Groceries": ["bigbasket", "blinkit", "zepto", "dmart", "grofers", "instamart", "kirana", "supermarket",
                  "grocery", "groceries", "reliance fresh", "vegetable", "milk", "dairy", "provision"],
    "Transport": ["uber", "ola", "rapido", "metro", "bus", "auto", "parking", "fastag", "toll", "pmpml", "cab", "taxi"],
    "Fuel": ["petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "indian oil", "bharat petroleum", "shell", "cng"],
    "Shopping": ["amazon", "flipkart", "myntra", "ajio", "meesho", "croma", "decathlon", "lifestyle", "shopping",
                 "westside", "zudio", "clothes", "shoes"],
    "Bills & Utilities": ["electricity", "msedcl", "mahadiscom", "water bill", "gas bill", "airtel", "jio", "vodafone",
                          "broadband", "recharge", "postpaid", "bill", "wifi"],
    "Rent": ["rent", "landlord", "maintenance society", "hostel", "pg "],
    "Entertainment": ["bookmyshow", "pvr", "inox", "cinema", "movie", "steam", "concert", "game", "wonderla"],
    "Health": ["pharmacy", "apollo", "medplus", "hospital", "clinic", "doctor", "1mg", "pharmeasy", "medical",
               "diagnostic", "lab", "medicine", "dental"],
    "Education": ["udemy", "coursera", "college", "school", "tuition", "books", "exam", "university", "course", "fees"],
    "Travel": ["irctc", "makemytrip", "goibibo", "indigo", "air india", "oyo", "hotel", "redbus", "airbnb", "flight",
               "train", "trip"],
    "Subscriptions": ["netflix", "spotify", "prime", "hotstar", "youtube premium", "icloud", "google one",
                      "subscription", "chatgpt", "sonyliv"],
    "Personal Care": ["salon", "spa", "urban company", "nykaa", "gym", "cult", "haircut", "parlour", "barber"],
    "Loan & EMI": ["emi", "loan", "bajaj finance", "finserv", "credit card payment"],
    "Gifts & Donations": ["donation", "gift", "temple", "ngo", "trust", "charity"],
    "Salary": ["salary", "payroll", "stipend", "wages"],
    "Freelance": ["freelance", "upwork", "fiverr", "client", "invoice"],
    "Interest": ["interest", "dividend", "int.pd", "int pd"],
    "Refunds": ["refund", "cashback", "reversal"],
}

_NOISE = re.compile(
    r"\b(upi|neft|imps|rtgs|pos|dr|cr|ach|nach|ecs|txn|ref|ybl|okaxis|oksbi|okhdfcbank|okicici|paytm|ibl|axl|apl|"
    r"hdfc|icic|sbin|yesb|utib|kkbk|payment|to|from|by|the|pvt|ltd|india|limited|private|purchase|debit|card)\b"
)


def normalise(text: str) -> str:
    """Turn a bank narration into the words that matter: 'UPI/DR/4512/SWIGGY/YESB' becomes 'swiggy'."""
    t = (text or "").lower()
    t = re.sub(r"[^a-z0-9.\u0900-\u097f ]+", " ", t)
    t = re.sub(r"\b\w*\d{3,}\w*\b", " ", t)
    t = _NOISE.sub(" ", t)
    return re.sub(r"\s+", " ", t).strip()


def rule_category(text: str, txn_type: str = "EXPENSE") -> tuple[str, bool]:
    """Keyword baseline. Returns the category and whether any keyword matched."""
    t = f" {normalise(text)} "
    allowed = INCOME if txn_type == "INCOME" else EXPENSE
    best, best_len = None, 0
    for cat in allowed:
        for kw in KEYWORDS.get(cat, []):
            if len(kw) > best_len and re.search(rf"(?<![a-z]){re.escape(kw.strip())}(?![a-z])", t):
                best, best_len = cat, len(kw)
    if best:
        return best, True
    return ("Other Income" if txn_type == "INCOME" else "Other"), False
