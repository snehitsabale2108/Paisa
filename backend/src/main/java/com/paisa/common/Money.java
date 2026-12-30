package com.paisa.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    private Money() {
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal divide(BigDecimal a, long b) {
        return b == 0 ? BigDecimal.ZERO : a.divide(BigDecimal.valueOf(b), 2, RoundingMode.HALF_UP);
    }

    /** What percent a is of b, as a whole number. */
    public static int percent(BigDecimal a, BigDecimal b) {
        if (b == null || b.signum() == 0) {
            return 0;
        }
        return a.multiply(BigDecimal.valueOf(100)).divide(b, 0, RoundingMode.HALF_UP).intValue();
    }

    /** 123456.5 becomes ₹1,23,457. */
    public static String text(BigDecimal value) {
        BigDecimal whole = nz(value).setScale(0, RoundingMode.HALF_UP);
        String digits = whole.abs().toPlainString();
        StringBuilder out = new StringBuilder();
        if (digits.length() > 3) {
            String head = digits.substring(0, digits.length() - 3);
            for (int i = 0; i < head.length(); i++) {
                out.append(head.charAt(i));
                int left = head.length() - 1 - i;
                if (left > 0 && left % 2 == 0) {
                    out.append(',');
                }
            }
            out.append(',').append(digits.substring(digits.length() - 3));
        } else {
            out.append(digits);
        }
        return (whole.signum() < 0 ? "-₹" : "₹") + out;
    }
}
