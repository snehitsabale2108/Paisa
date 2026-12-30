package com.paisa.bills;

import java.time.LocalDate;

public enum Frequency {
    WEEKLY(6, 8), MONTHLY(26, 35), QUARTERLY(84, 98), YEARLY(350, 380);

    /** Shortest and longest gap in days that still counts as this rhythm. */
    final int minGap;
    final int maxGap;

    Frequency(int minGap, int maxGap) {
        this.minGap = minGap;
        this.maxGap = maxGap;
    }

    public LocalDate next(LocalDate from) {
        return switch (this) {
            case WEEKLY -> from.plusWeeks(1);
            case MONTHLY -> from.plusMonths(1);
            case QUARTERLY -> from.plusMonths(3);
            case YEARLY -> from.plusYears(1);
        };
    }

    /** What one payment works out to per month. */
    public double perMonth() {
        return switch (this) {
            case WEEKLY -> 52.0 / 12;
            case MONTHLY -> 1;
            case QUARTERLY -> 1.0 / 3;
            case YEARLY -> 1.0 / 12;
        };
    }
}
