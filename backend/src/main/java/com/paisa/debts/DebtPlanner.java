package com.paisa.debts;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Plays the months forward to see when every loan is paid. Money freed by a finished loan goes to the next one. */
public final class DebtPlanner {

    private static final int MAX_MONTHS = 600;
    private static final BigDecimal MONTHS_PERCENT = BigDecimal.valueOf(1200);

    private DebtPlanner() {
    }

    public record Loan(String name, BigDecimal balance, BigDecimal annualRate, BigDecimal monthlyPayment) {
    }

    public record Step(String name, int month) {
    }

    /** months is -1 when the payments do not even cover the interest. */
    public record Plan(int months, BigDecimal interest, List<Step> order) {
    }

    /** Smallest loan first. */
    public static Plan snowball(List<Loan> loans, BigDecimal extra) {
        return run(loans, extra, Comparator.comparing(Loan::balance));
    }

    /** Highest interest first. */
    public static Plan avalanche(List<Loan> loans, BigDecimal extra) {
        return run(loans, extra, Comparator.comparing(Loan::annualRate).reversed());
    }

    private static Plan run(List<Loan> loans, BigDecimal extra, Comparator<Loan> first) {
        List<Loan> order = loans.stream().sorted(first).toList();
        BigDecimal[] left = order.stream().map(Loan::balance).toArray(BigDecimal[]::new);
        BigDecimal pot = order.stream().map(Loan::monthlyPayment).reduce(extra, BigDecimal::add);
        BigDecimal interest = BigDecimal.ZERO;
        List<Step> done = new ArrayList<>();
        for (int month = 1; month <= MAX_MONTHS; month++) {
            BigDecimal free = pot;
            for (int i = 0; i < left.length; i++) {
                if (left[i].signum() == 0) {
                    continue;
                }
                BigDecimal charge = left[i].multiply(order.get(i).annualRate()).divide(MONTHS_PERCENT, MathContext.DECIMAL64)
                        .setScale(2, RoundingMode.HALF_UP);
                interest = interest.add(charge);
                left[i] = left[i].add(charge);
                BigDecimal pay = order.get(i).monthlyPayment().min(left[i]);
                left[i] = left[i].subtract(pay);
                free = free.subtract(pay);
            }
            for (int i = 0; i < left.length && free.signum() > 0; i++) {
                BigDecimal pay = free.min(left[i]);
                left[i] = left[i].subtract(pay);
                free = free.subtract(pay);
            }
            boolean open = false;
            for (int i = 0; i < left.length; i++) {
                String name = order.get(i).name();
                int index = i;
                if (left[i].signum() == 0) {
                    if (done.stream().noneMatch(s -> s.name().equals(name + "\u0000" + index))) {
                        done.add(new Step(name + "\u0000" + index, month));
                    }
                } else {
                    open = true;
                }
            }
            if (!open) {
                return new Plan(month, interest, clean(done));
            }
        }
        return new Plan(-1, interest, clean(done));
    }

    /** Two loans may share a name, so the position is kept inside the name until the end. */
    private static List<Step> clean(List<Step> steps) {
        return steps.stream().map(s -> new Step(s.name().substring(0, s.name().indexOf('\u0000')), s.month())).toList();
    }
}
