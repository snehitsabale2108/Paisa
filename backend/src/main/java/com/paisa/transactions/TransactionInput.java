package com.paisa.transactions;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionInput(
        @NotNull(message = "Choose spent, received or moved.")
        @Pattern(regexp = "INCOME|EXPENSE|TRANSFER", message = "Choose spent, received or moved.") String type,
        @NotNull(message = "Enter an amount.")
        @DecimalMin(value = "0.01", message = "Enter an amount above zero.")
        @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal amount,
        @NotNull(message = "Choose a date.") LocalDate txnDate,
        @NotNull(message = "Choose an account.") Long accountId,
        Long toAccountId,
        Long categoryId,
        Long suggestedCategoryId,
        @Size(max = 80, message = "Use a shorter name.") String merchant,
        @Size(max = 250, message = "Use a shorter note.") String note,
        @Size(max = 160, message = "Use fewer tags.") String tags,
        @Size(max = 80) String receiptFile) {
}
