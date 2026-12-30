package com.paisa.splits;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class SplitMath {

    private SplitMath() {
    }

    /** Divides equally without losing a paisa: 100 by 3 gives 33.34, 33.33, 33.33. */
    public static List<BigDecimal> equal(BigDecimal total, int people) {
        BigDecimal paise = total.setScale(2, RoundingMode.HALF_UP).movePointRight(2);
        BigDecimal[] parts = paise.divideAndRemainder(BigDecimal.valueOf(people));
        List<BigDecimal> out = new ArrayList<>();
        for (int i = 0; i < people; i++) {
            BigDecimal extra = i < parts[1].intValue() ? BigDecimal.ONE : BigDecimal.ZERO;
            out.add(parts[0].add(extra).movePointLeft(2).setScale(2, RoundingMode.HALF_UP));
        }
        return out;
    }
}
