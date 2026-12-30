package com.paisa.reports;

import com.paisa.accounts.AccountService;
import com.paisa.budgets.BudgetService;
import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.common.RateLimiter;
import com.paisa.insights.InsightService;
import com.paisa.ml.MlClient;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import com.paisa.user.UserRepository;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final InsightService insights;
    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final AccountService accounts;
    private final BudgetService budgets;
    private final UserRepository users;
    private final MlClient ml;
    private final RateLimiter limiter;

    public ReportController(InsightService insights, TransactionRepository transactions, CategoryService categories,
                            AccountService accounts, BudgetService budgets, UserRepository users, MlClient ml, RateLimiter limiter) {
        this.insights = insights;
        this.transactions = transactions;
        this.categories = categories;
        this.accounts = accounts;
        this.budgets = budgets;
        this.users = users;
        this.ml = ml;
        this.limiter = limiter;
    }

    @GetMapping("/monthly")
    public ResponseEntity<byte[]> monthly(@RequestParam(required = false) String month, @RequestParam(defaultValue = "pdf") String format) {
        if (!format.equals("pdf") && !format.equals("xlsx")) {
            throw ApiException.badRequest("Choose PDF or Excel.");
        }
        Long userId = CurrentUser.id();
        limiter.check("report:" + userId, 20, 10);
        YearMonth m = Dates.month(month);
        byte[] file = ml.report(format, content(userId, m));
        String type = format.equals("pdf") ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"paisa-" + m + "." + format + "\"")
                .contentType(MediaType.parseMediaType(type)).body(file);
    }

    private Map<String, Object> content(Long userId, YearMonth m) {
        InsightService.Totals t = insights.totals(userId, m.atDay(1), m.atEndOfMonth());
        Map<Long, Category> names = categories.byId(userId);
        Map<Long, String> accountNames = new HashMap<>();
        accounts.list(userId).forEach(a -> accountNames.put(a.id(), a.name()));

        List<Map<String, Object>> cats = new ArrayList<>();
        for (var c : transactions.categoryTotals(userId, "EXPENSE", m.atDay(1), m.atEndOfMonth())) {
            Category cat = c.getCategoryId() == null ? null : names.get(c.getCategoryId());
            cats.add(row("name", cat == null ? "Uncategorized" : cat.getName(), "amount", c.getTotal(),
                    "share", Money.percent(c.getTotal(), t.expense())));
        }
        List<Map<String, Object>> limits = new ArrayList<>();
        budgets.list(userId, m).forEach(b -> limits.add(row("name", b.category(), "limit", b.limit(), "spent", b.spent(), "percent", b.percent())));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Transaction x : transactions.findByUserIdAndTxnDateBetweenOrderByTxnDateDescIdDesc(userId, m.atDay(1), m.atEndOfMonth())) {
            Category cat = names.get(x.getCategoryId());
            rows.add(row("date", x.getTxnDate().toString(), "merchant", x.getMerchant(), "note", x.getNote(), "type", x.getType(),
                    "category", "TRANSFER".equals(x.getType()) ? "Moved between accounts" : cat == null ? "Uncategorized" : cat.getName(),
                    "account", accountNames.get(x.getAccountId()), "amount", x.getAmount()));
        }
        return row("userName", users.findById(userId).orElseThrow().getName(), "monthName", Dates.name(m), "income", t.income(),
                "expense", t.expense(), "net", t.net(), "categories", cats, "budgets", limits, "transactions", rows,
                "insights", insights.monthly(userId, m).insights().stream().map(i -> i.title() + ". " + i.text()).toList());
    }

    private static Map<String, Object> row(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
