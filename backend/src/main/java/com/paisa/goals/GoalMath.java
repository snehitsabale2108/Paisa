package com.paisa.goals;

import com.paisa.common.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** The sums behind savings goals. No database here, so they are easy to test. */
public final class GoalMath {

    private GoalMath() {
    }

    public static BigDecimal remaining(BigDecimal target, BigDecimal saved) {
        return target.subtract(Money.nz(saved)).max(BigDecimal.ZERO);
    }

    /** Months left, counting a started month as one. Never less than one. */
    public static int monthsLeft(LocalDate today, LocalDate target) {
        long whole = ChronoUnit.MONTHS.between(today, target);
        boolean extraDays = today.plusMonths(whole).isBefore(target);
        return (int) Math.max(1, whole + (extraDays ? 1 : 0));
    }

    /** How much to put aside each month to finish on time. */
    public static BigDecimal monthlyNeeded(BigDecimal target, BigDecimal saved, LocalDate today, LocalDate targetDate) {
        return remaining(target, saved).divide(BigDecimal.valueOf(monthsLeft(today, targetDate)), 0, RoundingMode.CEILING);
    }

    /** Months until the goal is reached, or -1 when nothing is being saved. */
    public static int monthsToReach(BigDecimal remaining, BigDecimal perMonth) {
        if (remaining.signum() <= 0) {
            return 0;
        }
        if (perMonth.signum() <= 0) {
            return -1;
        }
        return remaining.divide(perMonth, 0, RoundingMode.CEILING).intValue();
    }
}
