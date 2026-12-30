package com.paisa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.paisa.assistant.Question;
import com.paisa.assistant.Question.Intent;
import com.paisa.assistant.QuestionParser;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);
    private static final List<String> CATEGORIES = List.of("Food & Dining", "Groceries", "Rent", "Travel", "Loan & EMI");
    private static final List<String> MERCHANTS = List.of("Swiggy", "DMart", "Big Bazaar");

    private static Question ask(String q) {
        return QuestionParser.parse(q, TODAY, CATEGORIES, MERCHANTS);
    }

    @Test
    void understandsTheExampleFromThePlan() {
        Question q = ask("How much did I spend on food in November?");
        assertEquals(Intent.SPENT, q.intent());
        assertEquals("Food & Dining", q.category());
        assertEquals(LocalDate.of(2026, 11, 1), q.from());
        assertEquals(LocalDate.of(2026, 11, 30), q.to());
    }

    @Test
    void findsMerchantsAndPeriods() {
        Question q = ask("what did swiggy cost me last month");
        assertEquals("Swiggy", q.merchant());
        assertEquals(LocalDate.of(2026, 11, 1), q.from());
        assertEquals(LocalDate.of(2026, 12, 24), ask("spending in the last 7 days").from());
        assertEquals(LocalDate.of(2025, 2, 1), ask("rent in feb 2025").from());
        assertEquals(LocalDate.of(2026, 12, 1), ask("How much did I spend?").from());
    }

    @Test
    void picksTheRightQuery() {
        assertEquals(Intent.SAFE_TO_SPEND, ask("How much can I spend today?").intent());
        assertEquals(Intent.SPENT, ask("How much did I spend today?").intent());
        assertEquals(Intent.BILLS, ask("Which bills are due?").intent());
        assertEquals(Intent.TOP_CATEGORIES, ask("Where did my money go this month?").intent());
        assertEquals(Intent.BIGGEST, ask("What was my biggest expense last month?").intent());
        assertEquals(Intent.SAVED, ask("How much did I save in October?").intent());
        assertEquals(Intent.FORECAST, ask("What will I spend next month?").intent());
        assertEquals(Intent.BALANCE, ask("What is my balance").intent());
        assertEquals(Intent.UNKNOWN, ask("Tell me a joke").intent());
    }

    @Test
    void mayIsOnlyAMonthWhenItIsMeantAsOne() {
        assertEquals("this month", ask("How much may I have spent on rent").period());
        assertEquals("in May 2026", ask("rent in may").period());
    }

    @Test
    void wordsInsideOtherWordsDoNotCount() {
        assertNull(ask("How much did I spend on parents").category());
    }
}
