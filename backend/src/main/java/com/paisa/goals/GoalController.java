package com.paisa.goals;

import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@RequestMapping("/api/goals")
public class GoalController {

    private final GoalRepository goals;
    private final GoalService service;

    public GoalController(GoalRepository goals, GoalService service) {
        this.goals = goals;
        this.service = service;
    }

    public record GoalInput(
            @NotBlank(message = "Give the goal a name.") @Size(max = 60, message = "Use a shorter name.") String name,
            @Size(max = 30) String icon,
            @NotNull(message = "Enter the target amount.") @DecimalMin(value = "1", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal target,
            @DecimalMin(value = "0", message = "This amount is not right.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal saved,
            @NotNull(message = "Choose a date.") LocalDate targetDate) {
    }

    public record AddInput(@NotNull(message = "Enter an amount.")
                           @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal amount) {
    }

    public record WhatIfInput(@NotNull(message = "Choose a goal.") Long goalId,
                              @NotNull(message = "Choose a category.") Long categoryId,
                              @Min(value = 0, message = "Choose 0 to 100%.") @Max(value = 100, message = "Choose 0 to 100%.") int cutPercent,
                              @NotNull(message = "Enter what you save each month.")
                              @DecimalMin(value = "0", message = "This amount is not right.") BigDecimal savingNow) {
    }

    @GetMapping
    public List<GoalService.GoalView> list() {
        return service.list(CurrentUser.id());
    }

    @PostMapping
    public GoalService.GoalView create(@Valid @RequestBody GoalInput in) {
        Goal g = new Goal();
        g.setUserId(CurrentUser.id());
        return save(g, in);
    }

    @PutMapping("/{id}")
    public GoalService.GoalView update(@PathVariable Long id, @Valid @RequestBody GoalInput in) {
        return save(service.owned(CurrentUser.id(), id), in);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        goals.deleteById(service.owned(CurrentUser.id(), id).getId());
        return Map.of("message", "Goal deleted.");
    }

    @PostMapping("/{id}/add")
    public GoalService.GoalView add(@PathVariable Long id, @Valid @RequestBody AddInput in) {
        return service.add(CurrentUser.id(), id, in.amount());
    }

    @PostMapping("/what-if")
    public GoalService.WhatIf whatIf(@Valid @RequestBody WhatIfInput in) {
        return service.whatIf(CurrentUser.id(), in.goalId(), in.categoryId(), in.cutPercent(), in.savingNow());
    }

    private GoalService.GoalView save(Goal g, GoalInput in) {
        g.setName(in.name().trim());
        g.setIcon(in.icon() == null || in.icon().isBlank() ? "target" : in.icon());
        g.setTargetAmount(in.target());
        g.setSavedAmount(in.saved() == null ? BigDecimal.ZERO : in.saved());
        g.setTargetDate(in.targetDate());
        return GoalService.view(goals.save(g));
    }
}
