"""Makes realistic but completely synthetic transactions. No real person's data is used anywhere."""
import random
from datetime import date, timedelta

import numpy as np
import pandas as pd

MERCHANTS: dict[str, list[str]] = {
    "Food & Dining": ["Swiggy", "Zomato", "Dominos Pizza", "Cafe Coffee Day", "Starbucks Coffee", "KFC", "Vaishali Restaurant",
                      "Behrouz Biryani", "Chai Point", "Wow Momo", "Haldirams Restaurant", "Goodluck Cafe", "Bedekar Misal",
                      "Burger King", "Faasos", "Hotel Shreyas Dining", "Kayani Bakery", "Theobroma", "Barbeque Nation",
                      "Sagar Ratna", "Punjabi Dhaba", "Taco Bell"],
    "Groceries": ["BigBasket", "Blinkit", "Zepto", "DMart", "Swiggy Instamart", "Reliance Fresh", "Shree Kirana Store",
                  "Chitale Dairy", "More Supermarket", "Star Bazaar", "Natures Basket", "Mahalaxmi Provision Store",
                  "Sai Vegetables", "Country Delight Milk", "Spencers", "Laxmi Kirana"],
    "Transport": ["Uber", "Ola Cabs", "Rapido", "Pune Metro", "PMPML Bus", "FASTag Toll", "Namma Yatri", "Mumbai Metro",
                  "Auto Rickshaw", "City Parking", "BluSmart", "Yulu Bike", "InDrive"],
    "Fuel": ["HPCL Petrol Pump", "Bharat Petroleum", "Indian Oil", "Shell Fuel", "Nayara Energy", "Jio-bp Station",
             "MNGL CNG Pump", "Highway Fuel Station", "Kothrud Petrol Pump"],
    "Shopping": ["Amazon", "Flipkart", "Myntra", "Ajio", "Meesho", "Croma", "Decathlon", "Zudio", "Westside", "Max Fashion",
                 "Lenskart", "Reliance Trends", "Ikea", "Pepperfry", "Vijay Sales", "Bata Shoes", "Titan Watches"],
    "Bills & Utilities": ["MSEDCL Electricity", "Airtel Postpaid", "Jio Recharge", "ACT Broadband", "Mahanagar Gas Bill",
                          "PMC Water Bill", "Vodafone Idea", "Tata Play DTH", "Hathway Broadband", "BESCOM Electricity"],
    "Rent": ["House Rent Landlord", "Flat Rent", "PG Rent Kothrud", "Society Maintenance", "Room Rent", "NoBroker Rent Pay"],
    "Entertainment": ["BookMyShow", "PVR Cinemas", "INOX Movies", "Steam Games", "Wonderla", "Imagicaa", "Smaaash",
                      "Cinepolis", "Prithvi Theatre", "Timezone Arcade"],
    "Health": ["Apollo Pharmacy", "MedPlus", "PharmEasy", "Tata 1mg", "Ruby Hall Clinic", "Dr Kulkarni Clinic",
               "Metropolis Diagnostics", "Sahyadri Hospital", "Wellness Forever", "Noble Medical Store", "Clove Dental"],
    "Education": ["Udemy", "Coursera", "College Fees", "Crossword Books", "Exam Fee", "University Fees", "Unacademy",
                  "Physics Wallah", "Appa Balwant Chowk Books", "Vidya Tuition Classes"],
    "Travel": ["IRCTC", "MakeMyTrip", "Goibibo", "IndiGo Airlines", "OYO Rooms", "RedBus", "Air India", "Airbnb", "Ixigo",
               "Cleartrip", "MSRTC Shivneri", "Zostel"],
    "Subscriptions": ["Netflix", "Spotify", "Amazon Prime", "Disney Hotstar", "YouTube Premium", "Google One", "iCloud",
                      "SonyLIV", "ChatGPT Subscription", "Zee5", "Kindle Unlimited"],
    "Personal Care": ["Naturals Salon", "Urban Company", "Nykaa", "Cult Fit Gym", "Jawed Habib Hair", "Lakme Salon",
                      "Golds Gym", "Royal Mens Parlour", "O2 Spa"],
    "Loan & EMI": ["Bajaj Finance EMI", "HDFC Loan EMI", "SBI Education Loan", "Credit Card Payment", "Home Loan EMI",
                   "Tata Capital", "Bike Loan EMI"],
    "Gifts & Donations": ["GiveIndia Donation", "Temple Trust", "Ketto", "Archies Gifts", "Ferns N Petals", "Akshaya Patra",
                          "Igp Gifts"],
    "Other": ["ATM Cash Withdrawal", "Self Transfer", "Rahul Sharma", "Priya Patil", "Miscellaneous", "Post Office",
              "Notary Services", "Suresh Enterprises"],
    "Salary": ["Salary Credit", "Infosys Payroll", "TCS Salary", "Stipend Credit", "Monthly Wages", "Persistent Systems Salary"],
    "Freelance": ["Upwork", "Fiverr", "Freelance Client", "Invoice Payment Client", "Toptal", "Design Project Client"],
    "Interest": ["Savings Interest", "FD Interest", "Int.Pd Quarterly", "Dividend Credit", "RD Interest"],
    "Refunds": ["Amazon Refund", "Cashback Credit", "Flipkart Refund", "UPI Reversal", "Myntra Refund"],
    "Other Income": ["Gift Received", "Rahul Sharma", "Cash Deposit", "Sold Old Phone", "Priya Patil"],
}

INCOME_CATS = {"Salary", "Freelance", "Interest", "Refunds", "Other Income"}

# typical spend, spread, visits a month
PROFILE = {
    "Food & Dining": (320, 0.55, 13), "Groceries": (640, 0.5, 7), "Transport": (170, 0.5, 11), "Fuel": (900, 0.3, 2.5),
    "Shopping": (1500, 0.7, 2.2), "Bills & Utilities": (850, 0.35, 3), "Rent": (13000, 0.02, 1),
    "Entertainment": (520, 0.5, 1.8), "Health": (600, 0.7, 1.2), "Education": (1300, 0.7, 0.6), "Travel": (2600, 0.7, 0.6),
    "Subscriptions": (330, 0.3, 2), "Personal Care": (550, 0.5, 1.2), "Loan & EMI": (4500, 0.02, 0.6),
    "Gifts & Donations": (900, 0.7, 0.5), "Other": (1000, 0.8, 1.2),
}
# Festival months cost more: Diwali shopping, summer travel, June college fees.
SEASON = {
    "Shopping": {9: 1.25, 10: 1.9, 11: 1.6, 1: 1.15}, "Gifts & Donations": {8: 1.5, 10: 2.0, 11: 1.8},
    "Travel": {5: 2.0, 12: 1.7, 10: 1.3}, "Education": {6: 2.5, 7: 1.6}, "Bills & Utilities": {4: 1.25, 5: 1.4, 6: 1.25},
    "Food & Dining": {10: 1.2, 12: 1.2}, "Groceries": {10: 1.25, 11: 1.15},
}


def _typo(rng: random.Random, s: str) -> str:
    if len(s) < 6 or rng.random() > 0.08:
        return s
    i = rng.randrange(1, len(s) - 1)
    return s[:i] + s[i + 1:]


def narration(rng: random.Random, merchant: str, income: bool = False) -> str:
    """Write the merchant the way Indian banks print it on a statement."""
    m = _typo(rng, merchant)
    ref = rng.randrange(10**11, 10**12)
    d = "CR" if income else "DR"
    style = rng.randrange(7)
    if style == 0:
        return f"UPI/{d}/{ref}/{m.upper()}/YESB/{m.lower().replace(' ', '')}@ybl"
    if style == 1:
        return f"UPI-{m.upper()}-{m.lower().replace(' ', '')}{rng.randrange(99)}@okaxis-{ref}"
    if style == 2:
        return f"POS {rng.randrange(1000, 9999)}XXXX{rng.randrange(1000, 9999)} {m.upper()} PUNE"
    if style == 3:
        return f"NEFT-{ref}-{m}"
    if style == 4:
        return m.upper()[:14]
    return m


def text_dataset(n: int = 9000, seed: int = 7) -> pd.DataFrame:
    """Labelled narrations for training the categorizer."""
    rng = random.Random(seed)
    cats = list(MERCHANTS)
    rows = []
    for _ in range(n):
        c = rng.choice(cats)
        m = rng.choice(MERCHANTS[c])
        rows.append((narration(rng, m, c in INCOME_CATS), c, m, "INCOME" if c in INCOME_CATS else "EXPENSE"))
    return pd.DataFrame(rows, columns=["text", "category", "merchant", "type"])


def user_history(seed: int, months: int = 24, end: date | None = None) -> pd.DataFrame:
    """A year or two of one invented person's spending."""
    rng = np.random.default_rng(seed)
    prng = random.Random(seed)
    end = end or date(2026, 11, 30)
    start_index = end.year * 12 + end.month - months
    scale = float(rng.lognormal(0, 0.35))
    cats = [c for c in PROFILE if c in ("Food & Dining", "Groceries", "Bills & Utilities", "Transport") or rng.random() < 0.75]
    habit = {c: float(rng.lognormal(0, 0.3)) for c in cats}
    drift = {c: float(rng.normal(0, 0.012)) for c in cats}
    favourites = {c: prng.sample(MERCHANTS[c], k=min(5, len(MERCHANTS[c]))) for c in cats}
    rows = []
    for k in range(months):
        idx = start_index + k
        y, m = idx // 12, idx % 12 + 1
        first = date(y, m, 1)
        days = ((date(y + (m == 12), m % 12 + 1, 1)) - first).days
        for c in cats:
            base, spread, visits = PROFILE[c]
            season = SEASON.get(c, {}).get(m, 1.0)
            fixed = c in ("Rent", "Loan & EMI", "Subscriptions")
            count = max(1, round(visits)) if fixed else rng.poisson(visits * (1 + (season - 1) * 0.5))
            for j in range(count):
                merchant = favourites[c][j % len(favourites[c])] if fixed else prng.choice(favourites[c])
                amount = base * scale * habit[c] * (1 + drift[c]) ** k * season ** 0.5
                if not fixed:
                    amount *= float(rng.lognormal(-spread**2 / 2, spread))
                day = min(days, 3 + 4 * j) if fixed else int(rng.integers(1, days + 1))
                rows.append((first + timedelta(days=day - 1), c, merchant, round(max(10, amount), 0)))
    return pd.DataFrame(rows, columns=["date", "category", "merchant", "amount"]).sort_values("date", ignore_index=True)


def monthly_matrix(df: pd.DataFrame) -> pd.DataFrame:
    """Rows are months, columns are categories, missing months are zero."""
    d = df.assign(month=pd.to_datetime(df["date"]).dt.to_period("M"))
    out = d.pivot_table(index="month", columns="category", values="amount", aggfunc="sum", fill_value=0)
    return out.reindex(pd.period_range(out.index.min(), out.index.max(), freq="M"), fill_value=0)
