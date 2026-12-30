package com.paisa.assistant;

import java.time.LocalDate;

/** A question turned into something the database can answer. */
public record Question(Intent intent, String category, String merchant, LocalDate from, LocalDate to, String period) {

    public enum Intent {
        SPENT, INCOME, SAVED, TOP_CATEGORIES, BIGGEST, COMPARE, BUDGETS, GOALS, BILLS, SAFE_TO_SPEND, BALANCE, FORECAST, HEALTH, UNKNOWN
    }
}
