package com.paisa.analytics;

import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.insights.InsightService;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final InsightService insights;

    public AnalyticsController(TransactionRepository transactions, CategoryService categories, InsightService insights) {
        this.transactions = transactions;
        this.categories = categories;
        this.insights = insights;
    }

    public record CategoryShare(Long categoryId, String category, BigDecimal amount, long entries, int percent) {
    }

    public record Day(LocalDate date, BigDecimal spent) {
    }

    /** The previous numbers cover the same days of the month before, so an unfinished month is compared fairly. */
    public record Summary(String month, String monthName, BigDecimal income, BigDecimal expense, BigDecimal net,
                          BigDecimal previousIncome, BigDecimal previousExpense, List<CategoryShare> categories,
                          List<Day> days, long uncategorized) {
    }

    public record MonthRow(String month, BigDecimal income, BigDecimal expense) {
    }

    @GetMapping("/summary")
    public Summary summary(@RequestParam(required = false) String month) {
        Long userId = CurrentUser.id();
        YearMonth m = Dates.month(month);
        LocalDate today = Dates.today();
        boolean running = m.equals(YearMonth.from(today));
        LocalDate from = m.atDay(1);
        LocalDate to = running ? today : m.atEndOfMonth();
        YearMonth prev = m.minusMonths(1);
        LocalDate prevTo = running ? prev.atDay(Math.min(today.getDayOfMonth(), prev.lengthOfMonth())) : prev.atEndOfMonth();
        InsightService.Totals now = insights.totals(userId, from, m.atEndOfMonth());
        InsightService.Totals before = insights.totals(userId, prev.atDay(1), prevTo);
        List<CategoryShare> shares = shares(userId, "EXPENSE", from, m.atEndOfMonth(), now.expense());
        Map<LocalDate, BigDecimal> perDay = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            perDay.put(d, BigDecimal.ZERO);
        }
        for (Transaction t : transactions.findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(userId, "EXPENSE", from, to)) {
            perDay.merge(t.getTxnDate(), t.getAmount(), BigDecimal::add);
        }
        List<Day> days = perDay.entrySet().stream().map(e -> new Day(e.getKey(), e.getValue())).toList();
        long uncategorized = shares.stream().filter(s -> s.categoryId() == null).mapToLong(CategoryShare::entries).sum();
        return new Summary(m.toString(), Dates.name(m), now.income(), now.expense(), now.net(), before.income(), before.expense(),
                shares, days, uncategorized);
    }

    @GetMapping("/categories")
    public List<CategoryShare> categories(@RequestParam(required = false) String month, @RequestParam(defaultValue = "EXPENSE") String type) {
        YearMonth m = Dates.month(month);
        String kind = "INCOME".equals(type) ? "INCOME" : "EXPENSE";
        InsightService.Totals t = insights.totals(CurrentUser.id(), m.atDay(1), m.atEndOfMonth());
        return shares(CurrentUser.id(), kind, m.atDay(1), m.atEndOfMonth(), "INCOME".equals(kind) ? t.income() : t.expense());
    }

    @GetMapping("/trends")
    public List<MonthRow> trends(@RequestParam(defaultValue = "6") int months) {
        int count = Math.min(24, Math.max(1, months));
        YearMonth last = YearMonth.from(Dates.today());
        YearMonth first = last.minusMonths(count - 1L);
        Map<String, BigDecimal[]> map = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            map.put(m.toString(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (var t : transactions.monthTotals(CurrentUser.id(), first.atDay(1), last.atEndOfMonth())) {
            map.get(t.getMonthKey())["INCOME".equals(t.getType()) ? 0 : 1] = t.getTotal();
        }
        return map.entrySet().stream().map(e -> new MonthRow(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();
    }

    private List<CategoryShare> shares(Long userId, String type, LocalDate from, LocalDate to, BigDecimal total) {
        Map<Long, Category> names = categories.byId(userId);
        List<CategoryShare> out = new ArrayList<>();
        for (var c : transactions.categoryTotals(userId, type, from, to)) {
            Category cat = c.getCategoryId() == null ? null : names.get(c.getCategoryId());
            out.add(new CategoryShare(c.getCategoryId(), cat == null ? "Uncategorized" : cat.getName(), c.getTotal(), c.getEntries(),
                    Money.percent(c.getTotal(), total)));
        }
        return out;
    }
}
