package com.paisa.investments;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;

/** The sums behind the investments page. No database here, so they are easy to test. */
public final class InvestmentMath {

    private InvestmentMath() {
    }

    /** Total profit or loss in percent, not per year. Null when nothing was invested. */
    public static BigDecimal gainPercent(BigDecimal invested, BigDecimal value) {
        if (invested.signum() <= 0) {
            return null;
        }
        return value.subtract(invested).multiply(BigDecimal.valueOf(100)).divide(invested, 1, RoundingMode.HALF_UP);
    }

    /** Taking out a quarter of the value also takes out a quarter of what was put in, so the percentage stays true. */
    public static BigDecimal investedAfterTakingOut(BigDecimal invested, BigDecimal value, BigDecimal out) {
        if (out.compareTo(value) >= 0) {
            return BigDecimal.ZERO;
        }
        return invested.multiply(value.subtract(out)).divide(value, 2, RoundingMode.HALF_UP);
    }

    /** A SIP on the 31st falls on the last day of shorter months. */
    public static LocalDate sipDate(YearMonth month, int day) {
        return month.atDay(Math.min(day, month.lengthOfMonth()));
    }
}
