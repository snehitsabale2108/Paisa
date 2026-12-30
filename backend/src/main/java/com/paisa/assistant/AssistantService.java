package com.paisa.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paisa.accounts.AccountService;
import com.paisa.assistant.Question.Intent;
import com.paisa.bills.RecurringPayment;
import com.paisa.bills.RecurringPaymentRepository;
import com.paisa.budgets.BudgetService;
import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.goals.GoalService;
import com.paisa.insights.HealthScore;
import com.paisa.insights.InsightService;
import com.paisa.insights.SafeToSpend;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Answers questions about the person's own money. The question becomes a fixed query, the database adds up the numbers and
 * the sentence is written here. A language model may only pick the query when the wording is unclear; it never does sums.
 */
@Service
public class AssistantService {

    public static final List<String> IDEAS = List.of("How much did I spend on food last month?", "Where did my money go this month?",
            "How much can I spend today?", "Which bills are due?");

    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final AccountService accounts;
    private final BudgetService budgets;
    private final GoalService goals;
    private final RecurringPaymentRepository bills;
    private final InsightService insights;
    private final LlmClient llm;
    private final ObjectMapper json;

    public AssistantService(TransactionRepository transactions, CategoryService categories, AccountService accounts,
                            BudgetService budgets, GoalService goals, RecurringPaymentRepository bills,
                            InsightService insights, LlmClient llm, ObjectMapper json) {
        this.transactions = transactions;
        this.categories = categories;
        this.accounts = accounts;
        this.budgets = budgets;
        this.goals = goals;
        this.bills = bills;
        this.insights = insights;
        this.llm = llm;
        this.json = json;
    }

    public record Row(String label, BigDecimal amount, String detail) {
    }

    public record Answer(String text, List<Row> rows, List<String> ideas, String link) {

        static Answer of(String text) {
            return new Answer(text, List.of(), List.of(), null);
        }
    }

    public Answer answer(Long userId, String message) {
        LocalDate today = Dates.today();
        Map<Long, Category> byId = categories.byId(userId);
        List<String> names = byId.values().stream().filter(c -> "EXPENSE".equals(c.getType())).map(Category::getName).toList();
        List<String> merchants = transactions.merchantTotals(userId, today.minusYears(2), today).stream().map(m -> m.getMerchant()).toList();
        Question q = QuestionParser.parse(message, today, names, merchants);
        if (q.intent() == Intent.UNKNOWN) {
            q = askModel(message, q, names).orElse(q);
        }
        return switch (q.intent()) {
            case SPENT -> spent(userId, q, byId);
            case INCOME -> income(userId, q);
            case SAVED -> saved(userId, q);
            case TOP_CATEGORIES -> top(userId, q, byId);
            case BIGGEST -> biggest(userId, q);
            case COMPARE -> compare(userId, q, byId);
            case BUDGETS -> budgets(userId);
            case GOALS -> goals(userId);
            case BILLS -> bills(userId, today);
            case SAFE_TO_SPEND -> safe(userId);
            case BALANCE -> balance(userId);
            case FORECAST -> forecast(userId, q);
            case HEALTH -> health(userId);
            case UNKNOWN -> new Answer("I can answer questions about your spending, income, budgets, goals and bills. Try one of these.",
                    List.of(), IDEAS, null);
        };
    }

    private Optional<Question> askModel(String message, Question fallback, List<String> names) {
        String rules = "Pick the query that answers a personal finance question. Reply with JSON only, for example "
                + "{\"intent\":\"SPENT\",\"category\":\"Groceries\"}. intent is one of " + Arrays.toString(Intent.values())
                + ". category is null or one of " + names + ". Use UNKNOWN if the question is not about the person's own money.";
        return llm.ask(rules, message).flatMap(text -> {
            try {
                JsonNode n = json.readTree(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1));
                String category = n.path("category").asText(null);
                return Optional.of(new Question(Intent.valueOf(n.path("intent").asText()), names.contains(category) ? category : null,
                        fallback.merchant(), fallback.from(), fallback.to(), fallback.period()));
            } catch (Exception e) { // anything that is not one of our queries is ignored
                return Optional.empty();
            }
        });
    }

    private Answer spent(Long userId, Question q, Map<Long, Category> byId) {
        if (q.merchant() != null) {
            return transactions.merchantTotals(userId, q.from(), q.to()).stream().filter(m -> m.getMerchant().equalsIgnoreCase(q.merchant())).findFirst()
                    .map(m -> new Answer("You spent " + Money.text(m.getTotal()) + " at " + m.getMerchant() + " " + q.period() + ", in " + payments(m.getEntries()) + ".",
                            List.of(), List.of(), "/transactions?q=" + m.getMerchant()))
                    .orElse(Answer.of("You did not spend anything at " + q.merchant() + " " + q.period() + "."));
        }
        if (q.category() != null) {
            Long id = CategoryService.idOf(byId.values(), q.category(), "EXPENSE");
            return transactions.categoryTotals(userId, "EXPENSE", q.from(), q.to()).stream().filter(c -> id != null && id.equals(c.getCategoryId())).findFirst()
                    .map(c -> new Answer("You spent " + Money.text(c.getTotal()) + " on " + q.category() + " " + q.period() + ", in " + payments(c.getEntries()) + ".",
                            merchantRows(userId, id, q), List.of(), "/transactions?categoryId=" + id))
                    .orElse(Answer.of("You did not spend anything on " + q.category() + " " + q.period() + "."));
        }
        BigDecimal total = insights.totals(userId, q.from(), q.to()).expense();
        if (total.signum() == 0) {
            return Answer.of("You have no spending recorded " + q.period() + ".");
        }
        return new Answer("You spent " + Money.text(total) + " " + q.period() + ".", categoryRows(userId, q, byId, total), List.of(), "/transactions");
    }

    private List<Row> merchantRows(Long userId, Long categoryId, Question q) {
        Map<String, BigDecimal> sums = new java.util.HashMap<>();
        for (Transaction t : transactions.search(userId, q.from(), q.to(), "EXPENSE", 0L, categoryId, "", 5000, 0)) {
            sums.merge(t.getMerchant() == null ? "Other" : t.getMerchant(), t.getAmount(), BigDecimal::add);
        }
        return sums.entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()).limit(5)
                .map(e -> new Row(e.getKey(), e.getValue(), null)).toList();
    }

    private List<Row> categoryRows(Long userId, Question q, Map<Long, Category> byId, BigDecimal total) {
        List<Row> rows = new ArrayList<>();
        for (var c : transactions.categoryTotals(userId, "EXPENSE", q.from(), q.to())) {
            if (rows.size() == 5) {
                break;
            }
            Category cat = c.getCategoryId() == null ? null : byId.get(c.getCategoryId());
            rows.add(new Row(cat == null ? "Uncategorized" : cat.getName(), c.getTotal(), Money.percent(c.getTotal(), total) + "%"));
        }
        return rows;
    }

    private Answer income(Long userId, Question q) {
        BigDecimal in = insights.totals(userId, q.from(), q.to()).income();
        return in.signum() == 0 ? Answer.of("You have no income recorded " + q.period() + ".")
                : Answer.of("You received " + Money.text(in) + " " + q.period() + ".");
    }

    private Answer saved(Long userId, Question q) {
        InsightService.Totals t = insights.totals(userId, q.from(), q.to());
        String sums = "You received " + Money.text(t.income()) + " and spent " + Money.text(t.expense()) + " " + q.period() + ". ";
        return Answer.of(t.net().signum() >= 0 ? sums + "That leaves " + Money.text(t.net()) + "." : sums + "That is " + Money.text(t.net().abs()) + " more than came in.");
    }

    private Answer top(Long userId, Question q, Map<Long, Category> byId) {
        BigDecimal total = insights.totals(userId, q.from(), q.to()).expense();
        List<Row> rows = categoryRows(userId, q, byId, total);
        if (rows.isEmpty()) {
            return Answer.of("You have no spending recorded " + q.period() + ".");
        }
        return new Answer("Most of your money went to " + rows.getFirst().label() + " " + q.period() + ": " + Money.text(rows.getFirst().amount())
                + ", or " + rows.getFirst().detail() + " of what you spent.", rows, List.of(), "/transactions");
    }

    private Answer biggest(Long userId, Question q) {
        List<Row> rows = transactions.findTop5ByUserIdAndTypeAndTxnDateBetweenOrderByAmountDesc(userId, "EXPENSE", q.from(), q.to()).stream()
                .map(t -> new Row(t.getMerchant() == null ? "Payment" : t.getMerchant(), t.getAmount(), Dates.day(t.getTxnDate()))).toList();
        return rows.isEmpty() ? Answer.of("You have no spending recorded " + q.period() + ".")
                : new Answer("Your biggest payment " + q.period() + " was " + Money.text(rows.getFirst().amount()) + " to " + rows.getFirst().label() + ".", rows, List.of(), null);
    }

    private Answer compare(Long userId, Question q, Map<Long, Category> byId) {
        LocalDate today = Dates.today();
        YearMonth month = YearMonth.from(today);
        YearMonth prev = month.minusMonths(1);
        LocalDate prevTo = prev.atDay(Math.min(today.getDayOfMonth(), prev.lengthOfMonth()));
        BigDecimal now;
        BigDecimal before;
        if (q.category() != null) {
            Long id = CategoryService.idOf(byId.values(), q.category(), "EXPENSE");
            now = categoryTotal(userId, id, month.atDay(1), today);
            before = categoryTotal(userId, id, prev.atDay(1), prevTo);
        } else {
            now = insights.totals(userId, month.atDay(1), today).expense();
            before = insights.totals(userId, prev.atDay(1), prevTo).expense();
        }
        BigDecimal diff = now.subtract(before);
        String what = q.category() == null ? "" : " on " + q.category();
        String result = diff.signum() == 0 ? "the same as" : Money.text(diff.abs()) + (diff.signum() > 0 ? " more than" : " less than");
        return new Answer("You have spent " + Money.text(now) + what + " so far this month. That is " + result + " the same days last month.",
                List.of(new Row("This month", now, null), new Row("Same days last month", before, null)), List.of(), null);
    }

    private BigDecimal categoryTotal(Long userId, Long categoryId, LocalDate from, LocalDate to) {
        return transactions.categoryTotals(userId, "EXPENSE", from, to).stream().filter(c -> categoryId != null && categoryId.equals(c.getCategoryId()))
                .map(c -> c.getTotal()).findFirst().orElse(BigDecimal.ZERO);
    }

    private Answer budgets(Long userId) {
        var list = budgets.list(userId, YearMonth.from(Dates.today()));
        if (list.isEmpty()) {
            return new Answer("You have not set any budgets this month.", List.of(), List.of(), "/budgets");
        }
        long over = list.stream().filter(b -> b.percent() > 100).count();
        return new Answer(over == 0 ? "All your budgets are within their limit." : over == 1 ? "One budget is over its limit." : over + " budgets are over their limit.",
                list.stream().map(b -> new Row(b.category(), b.spent(), b.percent() + "% of " + Money.text(b.limit()))).toList(), List.of(), "/budgets");
    }

    private Answer goals(Long userId) {
        var list = goals.list(userId);
        return list.isEmpty() ? new Answer("You have not set any goals yet.", List.of(), List.of(), "/goals")
                : new Answer("Here is how your goals are doing.", list.stream()
                .map(g -> new Row(g.name(), g.saved(), g.percent() + "% of " + Money.text(g.target()))).toList(), List.of(), "/goals");
    }

    private Answer bills(Long userId, LocalDate today) {
        List<RecurringPayment> due = bills.findByUserIdAndActiveTrueAndNextDueLessThanEqualOrderByNextDueAsc(userId, today.plusDays(30));
        if (due.isEmpty()) {
            return new Answer("No bills are due in the next 30 days.", List.of(), List.of(), "/bills");
        }
        BigDecimal sum = due.stream().map(RecurringPayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Answer((due.size() == 1 ? "One bill is" : due.size() + " bills are") + " due in the next 30 days, " + Money.text(sum) + " in total.",
                due.stream().map(b -> new Row(b.getMerchant(), b.getAmount(), Dates.day(b.getNextDue()))).toList(), List.of(), "/bills");
    }

    private Answer safe(Long userId) {
        SafeToSpend.Result s = insights.safeToSpend(userId);
        String text = s.today().signum() > 0 ? "You can spend " + Money.text(s.today()) + " today and still cover your bills and goals."
                : "There is nothing left to spend today if you want to cover your bills and goals.";
        return new Answer(text, List.of(
                new Row("Income this month", s.income(), null), new Row("Already spent", s.spent().add(s.spentToday()).negate(), null),
                new Row("Bills to come", s.bills().negate(), null), new Row("Set aside for goals", s.goals().negate(), null)), List.of(), null);
    }

    private Answer balance(Long userId) {
        var list = accounts.list(userId);
        return new Answer("You have " + Money.text(accounts.available(userId)) + " in your bank, cash and UPI accounts.",
                list.stream().map(a -> new Row(a.name(), a.balance(), null)).toList(), List.of(), "/accounts");
    }

    private Answer forecast(Long userId, Question q) {
        InsightService.ForecastView f = insights.forecast(userId);
        if (f.rows().isEmpty()) {
            return Answer.of("There is not enough history for a forecast yet. Add at least one full month of spending.");
        }
        if (q.category() != null) {
            for (InsightService.ForecastRow r : f.rows()) {
                if (r.category().equals(q.category())) {
                    return new Answer("You will probably spend about " + Money.text(r.amount()) + " on " + r.category() + " in " + f.monthName()
                            + ", somewhere between " + Money.text(r.low()) + " and " + Money.text(r.high()) + ".", List.of(), List.of(), "/insights");
                }
            }
        }
        return new Answer("You will probably spend about " + Money.text(f.total()) + " in " + f.monthName() + ".",
                f.rows().stream().limit(5).map(r -> new Row(r.category(), r.amount(), null)).toList(), List.of(), "/insights");
    }

    private Answer health(Long userId) {
        HealthScore.Result h = insights.healthScore(userId);
        if (h.score() == null) {
            return Answer.of("There is not enough data for a score yet. Add at least one full month of income and spending.");
        }
        StringBuilder text = new StringBuilder("Your financial health score is " + h.score() + " out of 100 (" + h.label().toLowerCase() + "). ");
        h.parts().stream().min(java.util.Comparator.comparingInt(HealthScore.Part::score)).ifPresent(p -> text.append("The weakest part is ")
                .append(p.name().toLowerCase()).append(": ").append(p.explanation()));
        return new Answer(text.toString(), List.of(), List.of(), "/insights");
    }

    private static String payments(long n) {
        return n == 1 ? "one payment" : n + " payments";
    }
}
