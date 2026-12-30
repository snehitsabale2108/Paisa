package com.paisa.common;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Counts recent calls in memory. Enough for one server; use Redis if you ever run several. */
@Component
public class RateLimiter {

    private static final long LONGEST_WINDOW_MS = 15 * 60_000L;

    private final Map<String, Deque<Long>> calls = new ConcurrentHashMap<>();

    public void check(String key, int limit, int minutes) {
        long now = System.currentTimeMillis();
        Deque<Long> times = calls.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst() < now - minutes * 60_000L) {
                times.pollFirst();
            }
            if (times.size() >= limit) {
                throw new ApiException(429, "Too many tries. Wait a few minutes and try again.");
            }
            times.addLast(now);
        }
    }

    @Scheduled(fixedDelay = LONGEST_WINDOW_MS)
    public void forgetOldCalls() {
        long limit = System.currentTimeMillis() - LONGEST_WINDOW_MS;
        calls.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() < limit;
            }
        });
    }
}
