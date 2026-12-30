package com.paisa.bills;

import com.paisa.accounts.AccountService;
import com.paisa.categories.CategoryService;
import com.paisa.common.CurrentUser;
import com.paisa.transactions.Transaction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final RecurringPaymentRepository bills;
    private final BillService service;
    private final CategoryService categories;
    private final AccountService accounts;

    public BillController(RecurringPaymentRepository bills, BillService service, CategoryService categories, AccountService accounts) {
        this.bills = bills;
        this.service = service;
        this.categories = categories;
        this.accounts = accounts;
    }

    public record BillInput(
            @NotBlank(message = "Who is it paid to?") @Size(max = 80, message = "Use a shorter name.") String merchant,
            @NotNull(message = "Enter an amount.") @DecimalMin(value = "0.01", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal amount,
            @NotNull(message = "Choose how often.")
            @Pattern(regexp = "WEEKLY|MONTHLY|QUARTERLY|YEARLY", message = "Choose how often.") String frequency,
            @NotNull(message = "Choose the next date.") LocalDate nextDue,
            Long categoryId, Long accountId, boolean active) {
    }

    public record BillList(BigDecimal perMonth, List<RecurringPayment> items) {
    }

    @GetMapping
    public BillList list() {
        Long userId = CurrentUser.id();
        return new BillList(service.perMonth(userId), bills.findByUserIdOrderByNextDueAsc(userId));
    }

    @PostMapping
    public RecurringPayment create(@Valid @RequestBody BillInput in) {
        RecurringPayment r = new RecurringPayment();
        r.setUserId(CurrentUser.id());
        return save(r, in);
    }

    @PutMapping("/{id}")
    public RecurringPayment update(@PathVariable Long id, @Valid @RequestBody BillInput in) {
        return save(service.owned(CurrentUser.id(), id), in);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        bills.deleteById(service.owned(CurrentUser.id(), id).getId());
        return Map.of("message", "Bill removed.");
    }

    @PostMapping("/detect")
    public Map<String, Object> detect() {
        return Map.of("added", service.detect(CurrentUser.id()));
    }

    @PostMapping("/{id}/pay")
    public Transaction pay(@PathVariable Long id) {
        return service.pay(CurrentUser.id(), id);
    }

    private RecurringPayment save(RecurringPayment r, BillInput in) {
        if (in.categoryId() != null) {
            categories.usable(in.categoryId(), r.getUserId(), "EXPENSE");
        }
        if (in.accountId() != null) {
            accounts.owned(in.accountId(), r.getUserId());
        }
        r.setMerchant(in.merchant().trim());
        r.setAmount(in.amount());
        r.setFrequency(in.frequency());
        r.setNextDue(in.nextDue());
        r.setCategoryId(in.categoryId());
        r.setAccountId(in.accountId());
        r.setActive(in.active());
        return bills.save(r);
    }
}
