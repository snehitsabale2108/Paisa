package com.paisa.goals;

import com.paisa.common.ApiException;
import com.paisa.common.Dates;
import com.paisa.common.Money;
import com.paisa.notifications.NotificationService;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoalService {

    private final GoalRepository goals;
    private final TransactionRepository transactions;
    private final NotificationService notifications;

    public GoalService(GoalRepository goals, TransactionRepository transactions, NotificationService notifications) {
        this.goals = goals;
        this.transactions = transactions;
        this.notifications = notifications;
    }

    public record GoalView(Long id, String name, String icon, BigDecimal target, BigDecimal saved, LocalDate targetDate,
                           int percent, BigDecimal monthlyNeeded, boolean late) {
    }

    public record WhatIf(BigDecimal averageSpend, BigDecimal extraPerMonth, int monthsNow, int monthsNew,
                         LocalDate dateNow, LocalDate dateNew) {
    }

    public List<GoalView> list(Long userId) {
        return goals.findByUserIdOrderByTargetDateAsc(userId).stream().map(GoalService::view).toList();
    }

    public static GoalView view(Goal g) {
        LocalDate today = Dates.today();
        boolean done = g.getSavedAmount().compareTo(g.getTargetAmount()) >= 0;
        return new GoalView(g.getId(), g.getName(), g.getIcon(), g.getTargetAmount(), g.getSavedAmount(), g.getTargetDate(),
                Math.min(100, g.getSavedAmount().multiply(BigDecimal.valueOf(100))
                        .divide(g.getTargetAmount(), 0, RoundingMode.DOWN).intValue()),
                GoalMath.monthlyNeeded(g.getTargetAmount(), g.getSavedAmount(), today, g.getTargetDate()),
                !done && g.getTargetDate().isBefore(today));
    }

    /** What all goals together need this month. */
    public BigDecimal neededThisMonth(Long userId) {
        return list(userId).stream().filter(g -> !g.late()).map(GoalView::monthlyNeeded).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Goal owned(Long userId, Long id) {
        return goals.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The goal"));
    }

    /** Adds money to a goal, or takes it out when the amount is negative. */
    @Transactional
    public GoalView add(Long userId, Long id, BigDecimal amount) {
        Goal g = owned(userId, id);
        BigDecimal saved = g.getSavedAmount().add(amount);
        if (saved.signum() < 0) {
            throw ApiException.badRequest("You can take out at most " + Money.text(g.getSavedAmount()) + ".");
        }
        boolean wasOpen = g.getSavedAmount().compareTo(g.getTargetAmount()) < 0;
        g.setSavedAmount(saved);
        goals.save(g);
        if (wasOpen && saved.compareTo(g.getTargetAmount()) >= 0) {
            notifications.add(userId, "GOAL", "You reached your goal: " + g.getName() + ".", "/goals", "goal:" + id);
        }
        return view(g);
    }

    /** "If I cut dining by 20%, when do I reach my goal?" */
    public WhatIf whatIf(Long userId, Long goalId, Long categoryId, int cutPercent, BigDecimal savingNow) {
        Goal g = owned(userId, goalId);
        YearMonth month = YearMonth.from(Dates.today());
        LocalDate from = month.minusMonths(3).atDay(1);
        LocalDate first = transactions.findFirstByUserIdOrderByTxnDateAsc(userId).map(t -> t.getTxnDate()).orElse(from);
        long months = Math.max(1, Math.min(3, java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(first), month)));
        BigDecimal spent = transactions.categoryTotals(userId, "EXPENSE", from, month.minusMonths(1).atEndOfMonth()).stream()
                .filter(t -> categoryId.equals(t.getCategoryId())).map(t -> t.getTotal()).findFirst().orElse(BigDecimal.ZERO);
        BigDecimal average = Money.divide(spent, months);
        BigDecimal extra = Money.round(average.multiply(BigDecimal.valueOf(cutPercent)).divide(BigDecimal.valueOf(100)));
        BigDecimal remaining = GoalMath.remaining(g.getTargetAmount(), g.getSavedAmount());
        int now = GoalMath.monthsToReach(remaining, savingNow);
        int then = GoalMath.monthsToReach(remaining, savingNow.add(extra));
        return new WhatIf(average, extra, now, then, now < 0 ? null : Dates.today().plusMonths(now),
                then < 0 ? null : Dates.today().plusMonths(then));
    }
}
