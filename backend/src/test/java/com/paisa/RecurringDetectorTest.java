package com.paisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paisa.bills.Frequency;
import com.paisa.bills.RecurringDetector;
import com.paisa.bills.RecurringDetector.Payment;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecurringDetectorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    private static Payment pay(String merchant, int amount, LocalDate date) {
        return new Payment(merchant, BigDecimal.valueOf(amount), date, 1L, 1L);
    }

    @Test
    void findsAMonthlySubscriptionEvenAfterAPriceRise() {
        var found = RecurringDetector.find(List.of(pay("Netflix", 499, LocalDate.of(2026, 9, 18)), pay("netflix", 499, LocalDate.of(2026, 10, 18)),
                pay("Netflix", 649, LocalDate.of(2026, 11, 18))), TODAY);
        assertEquals(1, found.size());
        assertEquals(Frequency.MONTHLY, found.getFirst().frequency());
        assertEquals(LocalDate.of(2026, 12, 18), found.getFirst().nextDue());
        assertEquals(BigDecimal.valueOf(649), found.getFirst().amount());
    }

    @Test
    void ignoresIrregularAndCancelledPayments() {
        assertTrue(RecurringDetector.find(List.of(pay("Swiggy", 300, LocalDate.of(2026, 11, 1)), pay("Swiggy", 280, LocalDate.of(2026, 11, 4)),
                pay("Swiggy", 310, LocalDate.of(2026, 11, 19)), pay("Swiggy", 290, LocalDate.of(2026, 12, 2))), TODAY).isEmpty());
        assertTrue(RecurringDetector.find(List.of(pay("Old Gym", 900, LocalDate.of(2026, 5, 5)), pay("Old Gym", 900, LocalDate.of(2026, 6, 5)),
                pay("Old Gym", 900, LocalDate.of(2026, 7, 5))), TODAY).isEmpty());
    }

    @Test
    void ignoresPaymentsWithVeryDifferentAmounts() {
        assertTrue(RecurringDetector.find(List.of(pay("Amazon", 200, LocalDate.of(2026, 9, 10)), pay("Amazon", 2500, LocalDate.of(2026, 10, 10)),
                pay("Amazon", 700, LocalDate.of(2026, 11, 10))), TODAY).isEmpty());
    }
}
