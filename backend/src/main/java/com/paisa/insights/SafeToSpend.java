package com.paisa.insights;

import com.paisa.common.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Works out how much can be spent today. Pure sums, so every step can be shown and tested. */
public final class SafeToSpend {

    private SafeToSpend() {
    }

    /**
     * @param income    money expected this month
     * @param spent     spent this month before today
     * @param spentToday spent today
     * @param bills     bills still to pay this month
     * @param goals     money to put aside for goals this month
     * @param leftover  what is left for the rest of the month, today included
     * @param perDay    the leftover spread over the remaining days
     * @param today     what can still be spent today
     * @param limitedByBalance true when the accounts hold less than the plan allows
     */
    public record Result(BigDecimal income, BigDecimal spent, BigDecimal spentToday, BigDecimal bills, BigDecimal goals,
                         BigDecimal leftover, BigDecimal perDay, BigDecimal today, int daysLeft, boolean limitedByBalance) {
    }

    public static Result of(BigDecimal income, BigDecimal spentBeforeToday, BigDecimal spentToday, BigDecimal bills,
                            BigDecimal goals, BigDecimal balance, int daysLeft) {
        BigDecimal plan = income.subtract(spentBeforeToday).subtract(bills).subtract(goals);
        // The balance already has today's spending taken out, so add it back to compare like with like.
        BigDecimal cash = balance.add(spentToday).subtract(bills);
        boolean limited = cash.compareTo(plan) < 0;
        BigDecimal leftover = limited ? cash : plan;
        BigDecimal perDay = leftover.max(BigDecimal.ZERO).divide(BigDecimal.valueOf(Math.max(1, daysLeft)), 0, RoundingMode.DOWN);
        BigDecimal today = perDay.subtract(spentToday).max(BigDecimal.ZERO).setScale(0, RoundingMode.DOWN);
        return new Result(Money.round(income), Money.round(spentBeforeToday), Money.round(spentToday), Money.round(bills),
                Money.round(goals), Money.round(leftover), perDay, today, daysLeft, limited);
    }
}
