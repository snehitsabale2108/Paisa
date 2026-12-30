package com.paisa.budgets;

import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService service;

    public BudgetController(BudgetService service) {
        this.service = service;
    }

    public record BudgetInput(
            @NotNull(message = "Choose a category.") Long categoryId,
            String month,
            @NotNull(message = "Enter an amount.")
            @DecimalMin(value = "1", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal limit) {
    }

    @GetMapping
    public List<BudgetService.BudgetView> list(@RequestParam(required = false) String month) {
        return service.list(CurrentUser.id(), Dates.month(month));
    }

    /** Creates the budget, or changes it when the category already has one this month. */
    @PostMapping
    public Budget save(@Valid @RequestBody BudgetInput in) {
        return service.save(CurrentUser.id(), in.categoryId(), Dates.month(in.month()), in.limit());
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
        return Map.of("message", "Budget removed.");
    }

    @PostMapping("/copy-previous")
    public Map<String, Object> copy(@RequestParam(required = false) String month) {
        return Map.of("copied", service.copyPrevious(CurrentUser.id(), Dates.month(month)));
    }

    @GetMapping("/suggestions")
    public List<BudgetService.Suggestion> suggestions(@RequestParam(required = false) String month) {
        return service.suggestions(CurrentUser.id(), Dates.month(month));
    }
}
