package com.paisa.insights;

import com.paisa.accounts.AccountService;
import com.paisa.assistant.LlmClient;
import com.paisa.assistant.NumberGuard;
import com.paisa.bills.BillService;
import com.paisa.budgets.BudgetService;
import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.goals.GoalService;
import com.paisa.investments.InvestmentService;
import com.paisa.ml.MlClient;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

@Service
public class InsightService {

    private static final BigDecimal MIN_CHANGE = BigDecimal.valueOf(300);

    private final TransactionRepository transactions;
    private final AccountService accounts;
    private final CategoryService categories;
    private final BudgetService budgets;
    private final GoalService goals;
    private final BillService bills;
    private final InvestmentService investments;
    private final PredictionRepository predictions;
    private final MonthlySummaryRepository summaries;
    private final MlClient ml;
    private final LlmClient llm;

    public InsightService(TransactionRepository transactions, AccountService accounts, CategoryService categories,
                          BudgetService budgets, GoalService goals, BillService bills, InvestmentService investments, PredictionRepository predictions,
                          MonthlySummaryRepository summaries, MlClient ml, LlmClient llm) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.categories = categories;
        this.budgets = budgets;
        this.goals = goals;
        this.bills = bills;
        this.investments = investments;
        this.predictions = predictions;
        this.summaries = summaries;
        this.ml = ml;
        this.llm = llm;
    }

    public record Totals(BigDecimal income, BigDecimal expense) {

        public BigDecimal net() {
            return income.subtract(expense);
        }
    }

    public record ForecastRow(Long categoryId, String category, BigDecimal amount, BigDecimal low, BigDecimal high,
                              BigDecimal lastMonth, String method) {
    }

    public record ForecastView(String month, String monthName, BigDecimal total, int monthsOfData, boolean modelUsed, List<ForecastRow> rows) {
    }

    public record Insight(String tone, String title, String text, String link) {
    }

    public record MonthlyView(String month, String monthName, String summary, List<Insight> insights) {
    }

    public Totals totals(Long userId, LocalDate from, LocalDate to) {
        BigDecimal in = BigDecimal.ZERO;
        BigDecimal out = BigDecimal.ZERO;
        for (var t : transactions.typeTotals(userId, from, to)) {
            if ("INCOME".equals(t.getType())) {
                in = t.getTotal();
            } else {
                out = t.getTotal();
            }
        }
        return new Totals(in, out);
    }

    /** Finished months with data, up to three. */
    private int fullMonths(Long userId, YearMonth month) {
        return transactions.findFirstByUserIdOrderByTxnDateAsc(userId)
                .map(t -> (int) Math.min(3, ChronoUnit.MONTHS.between(YearMonth.from(t.getTxnDate()), month))).orElse(0);
    }

    public SafeToSpend.Result safeToSpend(Long userId) {
        LocalDate today = Dates.today();
        YearMonth month = YearMonth.from(today);
        Totals before = today.getDayOfMonth() == 1 ? new Totals(BigDecimal.ZERO, BigDecimal.ZERO)
                : totals(userId, month.atDay(1), today.minusDays(1));
        Totals now = totals(userId, today, today);
        BigDecimal income = before.income().add(now.income());
        int months = fullMonths(userId, month);
        if (months > 0) {
            BigDecimal usual = Money.divide(totals(userId, month.minusMonths(months).atDay(1), month.minusMonths(1).atEndOfMonth()).income(), months);
            income = income.max(usual);
        }
        // In the last days of a month the money still has to feel like a normal week, so spread it over at least seven days.
        int daysLeft = Math.max(7, month.lengthOfMonth() - today.getDayOfMonth() + 1);
        LocalDate end = month.atEndOfMonth();
        BigDecimal toPay = bills.dueUntil(userId, end).add(investments.sipDueUntil(userId, end));
        BigDecimal setAside = goals.neededThisMonth(userId).add(investments.investedBetween(userId, month.atDay(1), today));
        return SafeToSpend.of(income, before.expense(), now.expense(), toPay, setAside, accounts.available(userId), daysLeft);
    }

    public HealthScore.Result healthScore(Long userId) {
        LocalDate today = Dates.today();
        YearMonth month = YearMonth.from(today);
        int months = fullMonths(userId, month);
        Double savings = null;
        Double cushion = null;
        Double loans = null;
        if (months > 0) {
            LocalDate from = month.minusMonths(months).atDay(1);
            LocalDate to = month.minusMonths(1).atEndOfMonth();
            Totals t = totals(userId, from, to);
            if (t.income().signum() > 0) {
                savings = t.net().doubleValue() / t.income().doubleValue();
                Long loanId = CategoryService.idOf(categories.visible(userId), "Loan & EMI", "EXPENSE");
                BigDecimal paid = transactions.categoryTotals(userId, "EXPENSE", from, to).stream()
                        .filter(c -> loanId != null && loanId.equals(c.getCategoryId())).map(c -> c.getTotal()).findFirst().orElse(BigDecimal.ZERO);
                loans = paid.doubleValue() / t.income().doubleValue();
            }
            if (t.expense().signum() > 0) {
                cushion = accounts.available(userId).doubleValue() / (t.expense().doubleValue() / months);
            }
        }
        List<BudgetService.BudgetView> b = budgets.list(userId, month);
        Double kept = b.isEmpty() ? null : (double) b.stream().filter(x -> x.percent() <= 100).count() / b.size();
        var g = goals.list(userId);
        Double onTrack = g.isEmpty() ? null : (double) g.stream().filter(x -> !x.late()).count() / g.size();
        return HealthScore.of(new HealthScore.Facts(savings, cushion, kept, loans, onTrack));
    }

    /** Next month's spending for each category. Uses finished months only, plus this one once it is nearly over. */
    public ForecastView forecast(Long userId) {
        LocalDate today = Dates.today();
        YearMonth current = YearMonth.from(today);
        YearMonth target = current.plusMonths(1);
        YearMonth last = today.getDayOfMonth() >= 25 ? current : current.minusMonths(1);
        YearMonth first = transactions.findFirstByUserIdOrderByTxnDateAsc(userId).map(t -> YearMonth.from(t.getTxnDate())).orElse(null);
        if (first == null || first.isAfter(last)) {
            return new ForecastView(target.toString(), Dates.name(target), BigDecimal.ZERO, 0, false, List.of());
        }
        if (first.isBefore(last.minusMonths(11))) {
            first = last.minusMonths(11);
        }
        int months = (int) ChronoUnit.MONTHS.between(first, last) + 1;
        Map<Long, double[]> history = new TreeMap<>();
        for (var t : transactions.categoryMonthTotals(userId, first.atDay(1), last.atEndOfMonth())) {
            int i = (int) ChronoUnit.MONTHS.between(first, YearMonth.parse(t.getMonthKey()));
            history.computeIfAbsent(t.getCategoryId(), k -> new double[months])[i] = t.getTotal().doubleValue();
        }
        Map<Long, Category> names = categories.byId(userId);
        List<Long> ids = history.keySet().stream().filter(names::containsKey).toList();
        List<MlClient.Series> series = ids.stream()
                .map(id -> new MlClient.Series(names.get(id).getName(), java.util.Arrays.stream(history.get(id)).boxed().toList())).toList();
        Optional<MlClient.Forecasts> answer = series.isEmpty() ? Optional.empty() : ml.forecast(target.getMonthValue(), series);
        List<ForecastRow> rows = new ArrayList<>();
        boolean model = false;
        for (int i = 0; i < ids.size(); i++) {
            double[] values = history.get(ids.get(i));
            MlClient.Forecast f = answer.isPresent() ? answer.get().results().get(i) : average(values);
            model |= "xgboost".equals(f.method());
            rows.add(new ForecastRow(ids.get(i), names.get(ids.get(i)).getName(), whole(f.amount()), whole(f.low()), whole(f.high()),
                    whole(values[values.length - 1]), f.method()));
        }
        rows.removeIf(r -> r.amount().compareTo(BigDecimal.TEN) < 0);
        rows.sort(Comparator.comparing(ForecastRow::amount).reversed());
        remember(userId, target, rows, answer.map(MlClient.Forecasts::version).orElse("average"));
        BigDecimal total = rows.stream().map(ForecastRow::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ForecastView(target.toString(), Dates.name(target), total, months, model, rows);
    }

    /** Used when the ML service is off: the average of the last three months. */
    private static MlClient.Forecast average(double[] values) {
        int n = Math.min(3, values.length);
        double sum = 0;
        for (int i = values.length - n; i < values.length; i++) {
            sum += values[i];
        }
        double avg = sum / n;
        return new MlClient.Forecast("", avg, avg * 0.75, avg * 1.25, "average", values.length);
    }

    private static BigDecimal whole(double v) {
        return BigDecimal.valueOf(Math.round(v));
    }

    private void remember(Long userId, YearMonth month, List<ForecastRow> rows, String version) {
        Map<Long, Prediction> known = new HashMap<>();
        predictions.findByUserIdAndMonthKey(userId, month.toString()).forEach(p -> known.put(p.getCategoryId(), p));
        List<Prediction> save = new ArrayList<>();
        for (ForecastRow r : rows) {
            Prediction p = known.getOrDefault(r.categoryId(), new Prediction());
            p.setUserId(userId);
            p.setCategoryId(r.categoryId());
            p.setMonthKey(month.toString());
            p.setPredictedAmount(r.amount());
            p.setMethod(r.method());
            p.setModelVersion(version);
            save.add(p);
        }
        predictions.saveAll(save);
    }

    /** What stood out in a month. An unfinished month is compared with the same days of the month before. */
    public MonthlyView monthly(Long userId, YearMonth month) {
        LocalDate today = Dates.today();
        boolean running = month.equals(YearMonth.from(today));
        LocalDate from = month.atDay(1);
        LocalDate to = running ? today : month.atEndOfMonth();
        YearMonth prev = month.minusMonths(1);
        LocalDate prevTo = running ? prev.atDay(Math.min(today.getDayOfMonth(), prev.lengthOfMonth())) : prev.atEndOfMonth();
        Totals now = totals(userId, from, to);
        Totals before = totals(userId, prev.atDay(1), prevTo);
        String than = running ? "the same days last month" : Dates.name(prev);
        List<Insight> list = new ArrayList<>();
        if (now.expense().signum() == 0 && now.income().signum() == 0) {
            return new MonthlyView(month.toString(), Dates.name(month), null, list);
        }
        if (before.expense().signum() > 0) {
            BigDecimal diff = now.expense().subtract(before.expense());
            boolean up = diff.signum() > 0;
            list.add(new Insight(up ? "warn" : "good", up ? "You spent more" : "You spent less",
                    Money.text(now.expense()) + (running ? " so far, " : " in total, ") + Money.text(diff.abs()) + (up ? " more than " : " less than ") + than + ".",
                    "/transactions"));
        }
        if (!running && now.income().signum() > 0) {
            int kept = Money.percent(now.net(), now.income());
            list.add(kept >= 0
                    ? new Insight(kept >= 20 ? "good" : "info", "You saved " + kept + "%", Money.text(now.net()) + " of " + Money.text(now.income()) + " stayed with you.", "/reports")
                    : new Insight("warn", "You spent more than you earned", "The gap was " + Money.text(now.net().abs()) + ".", "/reports"));
        }
        addCategoryChanges(list, userId, from, to, prev.atDay(1), prevTo, than);
        for (BudgetService.BudgetView b : budgets.list(userId, month)) {
            if (b.percent() > 100) {
                list.add(new Insight("warn", b.category() + " is over budget", Money.text(b.spent().subtract(b.limit())) + " over your limit of "
                        + Money.text(b.limit()) + ".", "/budgets"));
                break;
            }
        }
        transactions.merchantTotals(userId, from, to).stream().filter(m -> m.getEntries() >= 4)
                .max(Comparator.comparing(TransactionRepository.MerchantTotal::getEntries)).ifPresent(m ->
                list.add(new Insight("info", "Most visited: " + m.getMerchant(), m.getEntries() + " payments adding up to " + Money.text(m.getTotal()) + ".",
                        "/transactions?q=" + java.net.URLEncoder.encode(m.getMerchant(), java.nio.charset.StandardCharsets.UTF_8))));
        Long subs = CategoryService.idOf(categories.visible(userId), "Subscriptions", "EXPENSE");
        transactions.categoryTotals(userId, "EXPENSE", from, to).stream().filter(c -> subs != null && subs.equals(c.getCategoryId())).findFirst()
                .ifPresent(c -> list.add(new Insight("info", "Subscriptions cost " + Money.text(c.getTotal()),
                        "That is " + Money.text(c.getTotal().multiply(BigDecimal.valueOf(12))) + " a year at this rate.", "/bills")));
        return new MonthlyView(month.toString(), Dates.name(month), summary(userId, month, running, list), list);
    }

    private void addCategoryChanges(List<Insight> list, Long userId, LocalDate from, LocalDate to, LocalDate prevFrom, LocalDate prevTo, String than) {
        Map<Long, BigDecimal> change = new HashMap<>();
        transactions.categoryTotals(userId, "EXPENSE", from, to).forEach(c -> change.merge(c.getCategoryId() == null ? 0L : c.getCategoryId(), c.getTotal(), BigDecimal::add));
        Collection<TransactionRepository.CategoryTotal> old = transactions.categoryTotals(userId, "EXPENSE", prevFrom, prevTo);
        if (old.isEmpty()) {
            return;
        }
        old.forEach(c -> change.merge(c.getCategoryId() == null ? 0L : c.getCategoryId(), c.getTotal().negate(), BigDecimal::add));
        Map<Long, Category> names = categories.byId(userId);
        change.entrySet().stream().filter(e -> names.containsKey(e.getKey()) && e.getValue().compareTo(MIN_CHANGE) > 0)
                .max(Map.Entry.comparingByValue()).ifPresent(e -> list.add(new Insight("warn", names.get(e.getKey()).getName() + " went up",
                        Money.text(e.getValue()) + " more than " + than + ".", "/transactions?categoryId=" + e.getKey())));
        change.entrySet().stream().filter(e -> names.containsKey(e.getKey()) && e.getValue().compareTo(MIN_CHANGE.negate()) < 0)
                .min(Map.Entry.comparingByValue()).ifPresent(e -> list.add(new Insight("good", names.get(e.getKey()).getName() + " went down",
                        Money.text(e.getValue().abs()) + " less than " + than + ".", "/transactions?categoryId=" + e.getKey())));
    }

    /** A short paragraph from the language model, only when one is set up and only if every number in it is one we gave it. */
    private String summary(Long userId, YearMonth month, boolean running, List<Insight> list) {
        if (!llm.enabled() || running || list.isEmpty()) {
            return null;
        }
        Optional<MonthlySummary> saved = summaries.findByUserIdAndMonthKey(userId, month.toString());
        if (saved.isPresent()) {
            return saved.get().getContent();
        }
        StringBuilder facts = new StringBuilder();
        list.forEach(i -> facts.append("- ").append(i.title()).append(". ").append(i.text()).append('\n'));
        String text = llm.ask("You write short, friendly money summaries. Use only the facts given. Do not add numbers, advice or guesses. "
                        + "Two or three plain sentences. No lists.", "Facts for " + Dates.name(month) + ":\n" + facts)
                .filter(t -> NumberGuard.onlyKnownNumbers(t, facts + Dates.name(month))).orElse(null);
        if (text != null) {
            MonthlySummary s = new MonthlySummary();
            s.setUserId(userId);
            s.setMonthKey(month.toString());
            s.setContent(text);
            summaries.save(s);
        }
        return text;
    }
}
