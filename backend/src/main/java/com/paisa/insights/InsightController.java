package com.paisa.insights;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import com.paisa.common.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/insights")
public class InsightController {

    private final InsightService service;
    private final AnomalyService anomalies;
    private final RateLimiter limiter;

    public InsightController(InsightService service, AnomalyService anomalies, RateLimiter limiter) {
        this.service = service;
        this.anomalies = anomalies;
        this.limiter = limiter;
    }

    public record AnswerInput(@NotNull(message = "Choose an answer.")
                              @Pattern(regexp = "OK|PROBLEM", message = "Choose an answer.") String status) {
    }

    @GetMapping("/safe-to-spend")
    public SafeToSpend.Result safeToSpend() {
        return service.safeToSpend(CurrentUser.id());
    }

    @GetMapping("/health-score")
    public HealthScore.Result healthScore() {
        return service.healthScore(CurrentUser.id());
    }

    @GetMapping("/forecast")
    public InsightService.ForecastView forecast() {
        return service.forecast(CurrentUser.id());
    }

    @GetMapping("/monthly")
    public InsightService.MonthlyView monthly(@RequestParam(required = false) String month) {
        return service.monthly(CurrentUser.id(), Dates.month(month));
    }

    @GetMapping("/anomalies")
    public List<AnomalyService.AnomalyView> open() {
        return anomalies.open(CurrentUser.id());
    }

    @PostMapping("/anomalies/scan")
    public Map<String, Object> scan() {
        Long userId = CurrentUser.id();
        limiter.check("scan:" + userId, 20, 10);
        int found = anomalies.scan(userId);
        if (found < 0) {
            throw new ApiException(503, "The smart service is not running. Start the ml-service and try again.");
        }
        return Map.of("found", found);
    }

    @PostMapping("/anomalies/{id}")
    public Map<String, String> answer(@PathVariable Long id, @Valid @RequestBody AnswerInput in) {
        anomalies.answer(CurrentUser.id(), id, in.status());
        return Map.of("message", "Saved.");
    }
}
