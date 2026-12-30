package com.paisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paisa.assistant.NumberGuard;
import com.paisa.common.Money;
import com.paisa.debts.DebtPlanner;
import com.paisa.goals.GoalMath;
import com.paisa.insights.HealthScore;
import com.paisa.insights.SafeToSpend;
import com.paisa.splits.SplitMath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MoneyMathTest {

    private static BigDecimal n(String s) {
        return new BigDecimal(s);
    }

    @Test
    void writesRupeesTheIndianWay() {
        assertEquals("₹1,23,457", Money.text(n("123456.50")));
        assertEquals("₹999", Money.text(n("999")));
        assertEquals("₹10,00,000", Money.text(n("1000000")));
        assertEquals("-₹1,500", Money.text(n("-1500")));
    }

    @Test
    void safeToSpendSubtractsBillsAndGoals() {
        SafeToSpend.Result r = SafeToSpend.of(n("50000"), n("20000"), n("300"), n("5000"), n("5000"), n("90000"), 10);
        assertEquals(n("2000"), r.perDay());
        assertEquals(n("1700"), r.today());
        assertFalse(r.limitedByBalance());
    }

    @Test
    void safeToSpendNeverPromisesMoneyThatIsNotThere() {
        SafeToSpend.Result r = SafeToSpend.of(n("50000"), n("10000"), n("0"), n("2000"), n("0"), n("5000"), 10);
        assertTrue(r.limitedByBalance());
        assertEquals(n("300"), r.today());
        assertEquals(0, SafeToSpend.of(n("1000"), n("5000"), n("0"), n("0"), n("0"), n("0"), 5).today().signum());
    }

    @Test
    void healthScoreLeavesOutWhatCannotBeMeasured() {
        assertNull(HealthScore.of(new HealthScore.Facts(null, null, 1.0, null, null)).score());
        assertEquals(100, HealthScore.of(new HealthScore.Facts(0.3, 4.0, null, 0.0, null)).score());
        assertEquals(0, HealthScore.of(new HealthScore.Facts(-0.2, 0.0, null, 0.6, null)).score());
    }

    @Test
    void goalNeedsRoundedUpAmountEachMonth() {
        LocalDate today = LocalDate.of(2026, 12, 15);
        assertEquals(n("3334"), GoalMath.monthlyNeeded(n("10000"), n("0"), today, LocalDate.of(2027, 3, 15)));
        assertEquals(1, GoalMath.monthsLeft(today, LocalDate.of(2026, 12, 20)));
        assertEquals(-1, GoalMath.monthsToReach(n("500"), n("0")));
        assertEquals(0, GoalMath.monthsToReach(n("0"), n("0")));
    }

    @Test
    void splittingNeverLosesAPaisa() {
        List<BigDecimal> parts = SplitMath.equal(n("100"), 3);
        assertEquals(List.of(n("33.34"), n("33.33"), n("33.33")), parts);
        assertEquals(n("100.00"), parts.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void avalancheCostsNoMoreInterestThanSnowball() {
        List<DebtPlanner.Loan> loans = List.of(new DebtPlanner.Loan("Card", n("60000"), n("36"), n("3000")),
                new DebtPlanner.Loan("Bike", n("20000"), n("10"), n("1500")));
        DebtPlanner.Plan high = DebtPlanner.avalanche(loans, n("2000"));
        DebtPlanner.Plan small = DebtPlanner.snowball(loans, n("2000"));
        assertTrue(high.interest().compareTo(small.interest()) <= 0);
        assertEquals("Bike", small.order().getFirst().name());
        assertEquals(2, high.order().size());
    }

    @Test
    void noInterestLoanIsSimpleDivision() {
        DebtPlanner.Plan p = DebtPlanner.avalanche(List.of(new DebtPlanner.Loan("Phone", n("12000"), n("0"), n("1000"))), n("0"));
        assertEquals(12, p.months());
        assertEquals(0, p.interest().signum());
    }

    @Test
    void loanThatNeverEndsIsReported() {
        assertEquals(-1, DebtPlanner.avalanche(List.of(new DebtPlanner.Loan("Card", n("100000"), n("40"), n("500"))), n("0")).months());
    }

    @Test
    void inventedNumbersAreCaught() {
        assertTrue(NumberGuard.onlyKnownNumbers("You spent ₹12,500 on food.", "Food: 12500"));
        assertFalse(NumberGuard.onlyKnownNumbers("You spent ₹13,500 on food.", "Food: 12500"));
    }
}
