package com.paisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.paisa.investments.InvestmentMath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class InvestmentMathTest {

    private static BigDecimal n(String s) {
        return new BigDecimal(s);
    }

    @Test
    void gainIsMeasuredAgainstWhatWasPutIn() {
        assertEquals(n("15.0"), InvestmentMath.gainPercent(n("10000"), n("11500")));
        assertEquals(n("-20.0"), InvestmentMath.gainPercent(n("10000"), n("8000")));
        assertNull(InvestmentMath.gainPercent(n("0"), n("500")));
    }

    @Test
    void takingMoneyOutKeepsThePercentage() {
        BigDecimal left = InvestmentMath.investedAfterTakingOut(n("10000"), n("12000"), n("3000"));
        assertEquals(n("7500.00"), left);
        assertEquals(n("20.0"), InvestmentMath.gainPercent(left, n("9000")));
        assertEquals(0, InvestmentMath.investedAfterTakingOut(n("10000"), n("12000"), n("12000")).signum());
    }

    @Test
    void sipOnThe31stUsesTheLastDayOfShortMonths() {
        assertEquals(LocalDate.of(2027, 2, 28), InvestmentMath.sipDate(YearMonth.of(2027, 2), 31));
        assertEquals(LocalDate.of(2027, 3, 31), InvestmentMath.sipDate(YearMonth.of(2027, 3), 31));
    }
}
