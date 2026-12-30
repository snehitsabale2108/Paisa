package com.paisa.user;

import com.paisa.accounts.AccountRepository;
import com.paisa.auth.AuthService;
import com.paisa.bills.RecurringPaymentRepository;
import com.paisa.budgets.BudgetRepository;
import com.paisa.categories.CategoryRepository;
import com.paisa.common.ApiException;
import com.paisa.common.AuditService;
import com.paisa.common.CurrentUser;
import com.paisa.debts.DebtRepository;
import com.paisa.goals.GoalRepository;
import com.paisa.investments.InvestmentRepository;
import com.paisa.receipts.FileStorage;
import com.paisa.splits.SplitExpenseRepository;
import com.paisa.splits.SplitShareRepository;
import com.paisa.transactions.TransactionRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class ProfileController {

    private final UserRepository users;
    private final AuthService auth;
    private final AuditService audit;
    private final AccountRepository accounts;
    private final CategoryRepository categories;
    private final TransactionRepository transactions;
    private final BudgetRepository budgets;
    private final GoalRepository goals;
    private final RecurringPaymentRepository bills;
    private final DebtRepository debts;
    private final SplitExpenseRepository splits;
    private final SplitShareRepository shares;
    private final FileStorage files;
    private final InvestmentRepository investments;

    public ProfileController(UserRepository users, AuthService auth, AuditService audit, AccountRepository accounts,
                             CategoryRepository categories, TransactionRepository transactions, BudgetRepository budgets,
                             GoalRepository goals, RecurringPaymentRepository bills, DebtRepository debts,
                             SplitExpenseRepository splits, SplitShareRepository shares, FileStorage files,
                             InvestmentRepository investments) {
        this.users = users;
        this.auth = auth;
        this.audit = audit;
        this.accounts = accounts;
        this.categories = categories;
        this.transactions = transactions;
        this.budgets = budgets;
        this.goals = goals;
        this.bills = bills;
        this.debts = debts;
        this.splits = splits;
        this.shares = shares;
        this.files = files;
        this.investments = investments;
    }

    public record ProfileInput(
            @NotBlank(message = "Enter your name.") @Size(max = 80, message = "Use a shorter name.") String name,
            @Pattern(regexp = "en|hi|mr", message = "Choose English, Hindi or Marathi.") String language,
            boolean emailReminders) {
    }

    public record PasswordInput(
            String current,
            @NotBlank(message = "Enter a new password.")
            @Size(min = 8, max = 72, message = "Use 8 to 72 characters.") String next) {
    }

    public record DeleteInput(String password, String confirm) {
    }

    @GetMapping
    public UserView me() {
        return UserView.of(load());
    }

    @PutMapping
    public UserView update(@Valid @RequestBody ProfileInput in) {
        User u = load();
        u.setName(in.name().trim());
        if (in.language() != null) {
            u.setLanguage(in.language());
        }
        u.setEmailReminders(in.emailReminders());
        return UserView.of(users.save(u));
    }

    @PostMapping("/password")
    public Map<String, String> changePassword(@Valid @RequestBody PasswordInput in) {
        auth.changePassword(load(), in.current(), in.next());
        return Map.of("message", "Password changed.");
    }

    /** Everything Paisa holds about this person, in one file. */
    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export() {
        User u = load();
        Long id = u.getId();
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("profile", UserView.of(u));
        all.put("accounts", accounts.findByUserIdOrderByIdAsc(id));
        all.put("categories", categories.findByUserIdIsNullOrUserIdOrderByNameAsc(id));
        all.put("transactions", transactions.findByUserIdOrderByTxnDateDescIdDesc(id));
        all.put("budgets", budgets.findByUserId(id));
        all.put("goals", goals.findByUserIdOrderByTargetDateAsc(id));
        all.put("bills", bills.findByUserIdOrderByNextDueAsc(id));
        all.put("investments", investments.findByUserIdOrderByCurrentValueDesc(id));
        all.put("debts", debts.findByUserIdOrderByIdAsc(id));
        all.put("splits", splits.findByUserIdOrderBySplitDateDescIdDesc(id));
        all.put("splitShares", shares.findByUserId(id));
        audit.record(id, "DATA_EXPORTED");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"paisa-data.json\"")
                .body(all);
    }

    /** Removes the account and, through the foreign keys, every record that belongs to it. */
    @DeleteMapping
    @Transactional
    public Map<String, String> delete(@RequestBody DeleteInput in) {
        User u = load();
        if (u.getPasswordHash() != null) {
            auth.requirePassword(u, in.password());
        } else if (!u.getEmail().equalsIgnoreCase(in.confirm())) {
            throw ApiException.badRequest("Type your email address to confirm.");
        }
        users.deleteById(u.getId());
        files.deleteAll(u.getId());
        audit.record(null, "ACCOUNT_DELETED");
        return Map.of("message", "Your account and data are deleted.");
    }

    private User load() {
        return users.findById(CurrentUser.id()).orElseThrow(() -> new ApiException(401, "Please log in again."));
    }
}
