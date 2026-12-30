package com.paisa.common;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class Dates {

    public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private Dates() {
    }

    public static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    /** Reads "2026-11". An empty value means this month. */
    public static YearMonth month(String value) {
        if (value == null || value.isBlank()) {
            return YearMonth.from(today());
        }
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest("Use a month such as 2026-11.");
        }
    }

    public static String name(YearMonth month) {
        return month.format(MONTH_NAME);
    }

    public static String day(LocalDate date) {
        return date.format(DAY);
    }
}
