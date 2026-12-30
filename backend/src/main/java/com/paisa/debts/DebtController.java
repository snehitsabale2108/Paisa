package com.paisa.debts;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/debts")
public class DebtController {

    private final DebtRepository debts;

    public DebtController(DebtRepository debts) {
        this.debts = debts;
    }

    public record DebtInput(
            @NotBlank(message = "Give the loan a name.") @Size(max = 60, message = "Use a shorter name.") String name,
            @NotNull(message = "Enter what is left to pay.") @DecimalMin(value = "1", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal balance,
            @NotNull(message = "Enter the interest rate.") @DecimalMin(value = "0", message = "This rate is not right.")
            @DecimalMax(value = "100", message = "This rate is not right.")
            @Digits(integer = 3, fraction = 2, message = "This rate is not right.") BigDecimal annualRate,
            @NotNull(message = "Enter the monthly payment.") @DecimalMin(value = "1", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal monthlyPayment) {
    }

    /** "now" keeps today's payments with nothing extra, to show what the extra money changes. */
    public record Plans(DebtPlanner.Plan now, DebtPlanner.Plan avalanche, DebtPlanner.Plan snowball) {
    }

    @GetMapping
    public List<Debt> list() {
        return debts.findByUserIdOrderByIdAsc(CurrentUser.id());
    }

    @GetMapping("/plan")
    public Plans plan(@RequestParam(defaultValue = "0") BigDecimal extra) {
        List<DebtPlanner.Loan> loans = list().stream()
                .map(d -> new DebtPlanner.Loan(d.getName(), d.getBalance(), d.getAnnualRate(), d.getMonthlyPayment())).toList();
        if (loans.isEmpty()) {
            throw ApiException.badRequest("Add a loan first.");
        }
        BigDecimal more = extra.max(BigDecimal.ZERO);
        return new Plans(DebtPlanner.avalanche(loans, BigDecimal.ZERO), DebtPlanner.avalanche(loans, more), DebtPlanner.snowball(loans, more));
    }

    @PostMapping
    public Debt create(@Valid @RequestBody DebtInput in) {
        Debt d = new Debt();
        d.setUserId(CurrentUser.id());
        return save(d, in);
    }

    @PutMapping("/{id}")
    public Debt update(@PathVariable Long id, @Valid @RequestBody DebtInput in) {
        return save(owned(id), in);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        debts.deleteById(owned(id).getId());
        return Map.of("message", "Loan removed.");
    }

    private Debt owned(Long id) {
        return debts.findByIdAndUserId(id, CurrentUser.id()).orElseThrow(() -> ApiException.notFound("The loan"));
    }

    private Debt save(Debt d, DebtInput in) {
        d.setName(in.name().trim());
        d.setBalance(in.balance());
        d.setAnnualRate(in.annualRate());
        d.setMonthlyPayment(in.monthlyPayment());
        return debts.save(d);
    }
}
