package com.paisa.bills;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Finds payments that repeat: the same merchant, a regular gap and a similar amount each time. */
public final class RecurringDetector {

    private static final int MIN_TIMES = 3;
    private static final double AMOUNT_TOLERANCE = 0.35;

    private RecurringDetector() {
    }

    public record Payment(String merchant, BigDecimal amount, LocalDate date, Long categoryId, Long accountId) {
    }

    public record Found(String merchant, BigDecimal amount, Frequency frequency, LocalDate nextDue, Long categoryId, Long accountId) {
    }

    public static List<Found> find(List<Payment> payments, LocalDate today) {
        Map<String, List<Payment>> byMerchant = payments.stream()
                .filter(p -> p.merchant() != null && !p.merchant().isBlank())
                .collect(Collectors.groupingBy(p -> p.merchant().trim().toLowerCase(Locale.ROOT)));
        List<Found> out = new ArrayList<>();
        for (List<Payment> group : byMerchant.values()) {
            Found f = check(group, today);
            if (f != null) {
                out.add(f);
            }
        }
        out.sort(Comparator.comparing(Found::nextDue));
        return out;
    }

    private static Found check(List<Payment> group, LocalDate today) {
        List<Payment> list = group.stream().sorted(Comparator.comparing(Payment::date)).toList();
        if (list.size() < MIN_TIMES) {
            return null;
        }
        for (Frequency f : Frequency.values()) {
            int regular = 0;
            for (int i = 1; i < list.size(); i++) {
                long gap = ChronoUnit.DAYS.between(list.get(i - 1).date(), list.get(i).date());
                if (gap >= f.minGap && gap <= f.maxGap) {
                    regular++;
                }
            }
            if (regular < (list.size() - 1) * 0.8) {
                continue;
            }
            BigDecimal median = median(list);
            boolean similar = list.stream().allMatch(p -> p.amount().subtract(median).abs()
                    .compareTo(median.multiply(BigDecimal.valueOf(AMOUNT_TOLERANCE))) <= 0);
            Payment last = list.get(list.size() - 1);
            LocalDate next = f.next(last.date());
            // A payment that is more than two weeks late has probably been cancelled.
            if (!similar || next.isBefore(today.minusDays(14))) {
                return null;
            }
            return new Found(last.merchant(), last.amount(), f, next, last.categoryId(), last.accountId());
        }
        return null;
    }

    private static BigDecimal median(List<Payment> list) {
        List<BigDecimal> sorted = list.stream().map(Payment::amount).sorted().toList();
        int mid = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(mid)
                : sorted.get(mid - 1).add(sorted.get(mid)).divide(BigDecimal.TWO, 2, RoundingMode.HALF_UP);
    }
}
