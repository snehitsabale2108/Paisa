package com.paisa.assistant;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks that a language model has not made up a number. */
public final class NumberGuard {

    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");

    private NumberGuard() {
    }

    public static boolean onlyKnownNumbers(String text, String facts) {
        return numbers(facts).containsAll(numbers(text));
    }

    private static Set<String> numbers(String text) {
        Set<String> out = new HashSet<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String n = m.group().replace(",", "");
            out.add(n.contains(".") ? n.replaceAll("0+$", "").replaceAll("\\.$", "") : n);
        }
        return out;
    }
}
