package com.paisa.budgets;

import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.notifications.NotificationService;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetService {

    private final BudgetRepository budgets;
    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final NotificationService notifications;

    public BudgetService(BudgetRepository budgets, TransactionRepository transactions, CategoryService categories,
                         NotificationService notifications) {
        this.budgets = budgets;
        this.transactions = transactions;
        this.categories = categories;
        this.notifications = notifications;
    }

    public record BudgetView(Long id, Long categoryId, String category, BigDecimal limit, BigDecimal spent, int percent) {
    }

    public record Suggestion(Long categoryId, String category, BigDecimal amount) {
    }

    public List<BudgetView> list(Long userId, YearMonth month) {
        Map<Long, BigDecimal> spent = spent(userId, month.atDay(1), month.atEndOfMonth());
        Map<Long, Category> names = categories.byId(userId);
        List<BudgetView> out = new ArrayList<>();
        for (Budget b : budgets.findByUserIdAndMonthKey(userId, month.toString())) {
            Category c = names.get(b.getCategoryId());
            BigDecimal used = spent.getOrDefault(b.getCategoryId(), BigDecimal.ZERO);
            out.add(new BudgetView(b.getId(), b.getCategoryId(), c == null ? "Other" : c.getName(), b.getLimitAmount(), used,
                    Money.percent(used, b.getLimitAmount())));
        }
        out.sort(Comparator.comparingInt(BudgetView::percent).reversed());
        return out;
    }

    @Transactional
    public Budget save(Long userId, Long categoryId, YearMonth month, BigDecimal limit) {
        categories.usable(categoryId, userId, "EXPENSE");
        Budget b = budgets.findByUserIdAndCategoryIdAndMonthKey(userId, categoryId, month.toString()).orElseGet(Budget::new);
        b.setUserId(userId);
        b.setCategoryId(categoryId);
        b.setMonthKey(month.toString());
        b.setLimitAmount(limit);
        return budgets.save(b);
    }

    public void delete(Long userId, Long id) {
        Budget b = budgets.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The budget"));
        budgets.deleteById(b.getId());
    }

    /** Copies last month's budgets into this month, without touching the ones already set. */
    @Transactional
    public int copyPrevious(Long userId, YearMonth month) {
        List<Budget> now = budgets.findByUserIdAndMonthKey(userId, month.toString());
        int copied = 0;
        for (Budget old : budgets.findByUserIdAndMonthKey(userId, month.minusMonths(1).toString())) {
            if (now.stream().noneMatch(b -> b.getCategoryId().equals(old.getCategoryId()))) {
                save(userId, old.getCategoryId(), month, old.getLimitAmount());
                copied++;
            }
        }
        return copied;
    }

    /** The average of the last three finished months, rounded up to the next 100. */
    public List<Suggestion> suggestions(Long userId, YearMonth month) {
        Map<Long, Category> names = categories.byId(userId);
        LocalDate from = month.minusMonths(3).atDay(1);
        LocalDate first = transactions.findFirstByUserIdOrderByTxnDateAsc(userId).map(t -> t.getTxnDate()).orElse(from);
        long months = Math.max(1, Math.min(3, java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(first), month)));
        List<Budget> existing = budgets.findByUserIdAndMonthKey(userId, month.toString());
        List<Suggestion> out = new ArrayList<>();
        for (var t : transactions.categoryTotals(userId, "EXPENSE", from, month.minusMonths(1).atEndOfMonth())) {
            Category c = names.get(t.getCategoryId());
            if (c == null || existing.stream().anyMatch(b -> b.getCategoryId().equals(c.getId()))) {
                continue;
            }
            BigDecimal hundreds = t.getTotal().divide(BigDecimal.valueOf(months * 100), 0, RoundingMode.CEILING);
            out.add(new Suggestion(c.getId(), c.getName(), hundreds.multiply(BigDecimal.valueOf(100))));
        }
        return out;
    }

    /** Warns once at 80% and once at 100% of a budget. */
    public void checkAlert(Long userId, Long categoryId, LocalDate date) {
        YearMonth month = YearMonth.from(date);
        if (categoryId == null || !month.equals(YearMonth.from(Dates.today()))) {
            return;
        }
        budgets.findByUserIdAndCategoryIdAndMonthKey(userId, categoryId, month.toString()).ifPresent(b -> {
            BigDecimal used = spent(userId, month.atDay(1), month.atEndOfMonth()).getOrDefault(categoryId, BigDecimal.ZERO);
            int percent = Money.percent(used, b.getLimitAmount());
            int step = percent >= 100 ? 100 : percent >= 80 ? 80 : 0;
            if (step == 0) {
                return;
            }
            String name = categories.byId(userId).get(categoryId).getName();
            String message = step == 100
                    ? name + " is over budget: " + Money.text(used) + " spent of " + Money.text(b.getLimitAmount()) + "."
                    : "You have used " + percent + "% of your " + name + " budget. "
                            + Money.text(b.getLimitAmount().subtract(used)) + " is left.";
            notifications.add(userId, "BUDGET", message, "/budgets", "budget:" + month + ":" + categoryId + ":" + step);
        });
    }

    private Map<Long, BigDecimal> spent(Long userId, LocalDate from, LocalDate to) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (var t : transactions.categoryTotals(userId, "EXPENSE", from, to)) {
            map.put(t.getCategoryId(), t.getTotal());
        }
        return map;
    }
}
