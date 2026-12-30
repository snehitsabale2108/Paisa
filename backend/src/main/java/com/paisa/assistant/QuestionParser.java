package com.paisa.assistant;

import com.paisa.assistant.Question.Intent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Understands everyday money questions without any AI. The language model is asked only when this gives up. */
public final class QuestionParser {

    private static final Map<String, String> WORDS = new LinkedHashMap<>();

    static {
        put("Food & Dining", "food", "dining", "eating out", "restaurant", "restaurants", "eat");
        put("Groceries", "groceries", "grocery", "vegetables", "kirana");
        put("Transport", "transport", "travelling to work", "commute", "cab", "cabs", "auto", "bus", "metro");
        put("Fuel", "fuel", "petrol", "diesel", "cng");
        put("Shopping", "shopping", "clothes");
        put("Bills & Utilities", "bills and utilities", "utilities", "electricity", "recharge", "internet");
        put("Rent", "rent");
        put("Entertainment", "entertainment", "movies", "movie", "fun");
        put("Health", "health", "medicine", "medicines", "doctor", "medical");
        put("Education", "education", "college", "courses", "fees", "books");
        put("Travel", "travel", "trips", "trip", "flights", "trains");
        put("Subscriptions", "subscriptions", "subscription");
        put("Personal Care", "personal care", "salon", "gym", "haircut");
        put("Loan & EMI", "loan", "loans", "emi", "emis");
        put("Gifts & Donations", "gifts", "gift", "donations", "donation");
    }

    private static void put(String category, String... words) {
        for (String w : words) {
            WORDS.put(w, category);
        }
    }

    private QuestionParser() {
    }

    public record Period(LocalDate from, LocalDate to, String text, boolean stated) {
    }

    public static Question parse(String message, LocalDate today, List<String> categories, List<String> merchants) {
        String q = " " + message.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}&%.' ]", " ").replaceAll("\\s+", " ").trim() + " ";
        Period p = period(q, today);
        String category = category(q, categories);
        String merchant = merchants.stream().filter(m -> m.length() > 2 && has(q, m.toLowerCase(Locale.ROOT)))
                .max((a, b) -> Integer.compare(a.length(), b.length())).orElse(null);
        return new Question(intent(q, category, merchant), category, merchant, p.from(), p.to(), p.text());
    }

    private static Intent intent(String q, String category, String merchant) {
        if (hasAny(q, "safe to spend", "can i spend", "can i afford", "left to spend", "spend today") && !hasAny(q, "did i", "have i")) {
            return Intent.SAFE_TO_SPEND;
        }
        if (hasAny(q, "budget", "budgets")) {
            return Intent.BUDGETS;
        }
        if (hasAny(q, "goal", "goals")) {
            return Intent.GOALS;
        }
        if (hasAny(q, "forecast", "predict", "next month", "expect to spend", "will i spend")) {
            return Intent.FORECAST;
        }
        if (hasAny(q, "health score", "financial health", "my score")) {
            return Intent.HEALTH;
        }
        if (hasAny(q, "due", "upcoming", "bills to pay", "which bills", "what bills", "my bills", "next bill")) {
            return Intent.BILLS;
        }
        if (hasAny(q, "balance", "how much money do i have", "how much do i have")) {
            return Intent.BALANCE;
        }
        if (hasAny(q, "compare", "compared", "versus", " vs ", "than last month", "more or less")) {
            return Intent.COMPARE;
        }
        if (hasAny(q, "biggest", "largest", "highest", "most expensive")) {
            return hasAny(q, "category", "categories") ? Intent.TOP_CATEGORIES : Intent.BIGGEST;
        }
        if (hasAny(q, "where did", "where does", "top categories", "top category", "breakdown", "most on", "most of my money", "spend the most", "spending most")) {
            return Intent.TOP_CATEGORIES;
        }
        if (hasAny(q, "save", "saved", "savings", "saving", "left over")) {
            return Intent.SAVED;
        }
        if (hasAny(q, "earn", "earned", "income", "salary", "receive", "received", "money in")) {
            return Intent.INCOME;
        }
        if (hasAny(q, "spend", "spent", "spending", "pay", "paid", "cost", "expenses", "expense", "how much") || category != null || merchant != null) {
            return Intent.SPENT;
        }
        return Intent.UNKNOWN;
    }

    private static String category(String q, List<String> categories) {
        for (String c : categories) {
            if (has(q, c.toLowerCase(Locale.ROOT))) {
                return c;
            }
        }
        for (Map.Entry<String, String> e : WORDS.entrySet()) {
            if (has(q, e.getKey()) && categories.contains(e.getValue())) {
                return e.getValue();
            }
        }
        return null;
    }

    static Period period(String q, LocalDate today) {
        YearMonth month = YearMonth.from(today);
        if (has(q, "today")) {
            return new Period(today, today, "today", true);
        }
        if (has(q, "yesterday")) {
            return new Period(today.minusDays(1), today.minusDays(1), "yesterday", true);
        }
        Matcher last = Pattern.compile("(?:last|past) (\\d{1,3}) (day|week|month)s?").matcher(q);
        if (last.find()) {
            int n = Integer.parseInt(last.group(1));
            LocalDate from = switch (last.group(2)) {
                case "day" -> today.minusDays(n - 1L);
                case "week" -> today.minusWeeks(n).plusDays(1);
                default -> today.minusMonths(n).plusDays(1);
            };
            return new Period(from, today, "in the last " + n + " " + last.group(2) + (n == 1 ? "" : "s"), true);
        }
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (has(q, "this week")) {
            return new Period(monday, today, "this week", true);
        }
        if (has(q, "last week")) {
            return new Period(monday.minusWeeks(1), monday.minusDays(1), "last week", true);
        }
        if (has(q, "last month") || has(q, "previous month")) {
            return whole(month.minusMonths(1), "last month");
        }
        if (has(q, "this year")) {
            return new Period(today.withDayOfYear(1), today, "this year", true);
        }
        if (has(q, "last year")) {
            LocalDate start = today.minusYears(1).withDayOfYear(1);
            return new Period(start, start.with(TemporalAdjusters.lastDayOfYear()), "last year", true);
        }
        for (Month m : Month.values()) {
            String full = m.getDisplayName(TextStyle.FULL, Locale.ENGLISH).toLowerCase(Locale.ROOT);
            String shortName = full.substring(0, 3);
            // "may" and "mar" are too easy to confuse with ordinary words, so May needs "in may" and March its full name.
            String pattern = m == Month.MAY ? "(?:in|of|for|during|last) may" : m == Month.MARCH ? "march" : "(?:" + full + "|" + shortName + ")";
            Matcher named = Pattern.compile("(?<![a-z])" + pattern + "(?![a-z])(?: (20\\d\\d))?").matcher(q);
            if (named.find()) {
                int year = named.group(1) != null ? Integer.parseInt(named.group(1))
                        : m.getValue() > today.getMonthValue() ? today.getYear() - 1 : today.getYear();
                YearMonth ym = YearMonth.of(year, m);
                return whole(ym, "in " + m.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + year);
            }
        }
        return new Period(month.atDay(1), today, "this month", has(q, "this month"));
    }

    private static Period whole(YearMonth m, String text) {
        return new Period(m.atDay(1), m.atEndOfMonth(), text, true);
    }

    private static boolean hasAny(String q, String... words) {
        for (String w : words) {
            if (has(q, w.trim())) {
                return true;
            }
        }
        return false;
    }

    private static boolean has(String q, String word) {
        return q.contains(" " + word + " ") || q.contains(" " + word + ". ") || q.contains(" " + word + "'s ");
    }
}
