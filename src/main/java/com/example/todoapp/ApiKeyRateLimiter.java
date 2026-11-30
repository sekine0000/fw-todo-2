package com.example.todoapp;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;

public final class ApiKeyRateLimiter {
    private static final long HOUR = 3_600_000;
    private final ConcurrentHashMap<Long, Window> counters = new ConcurrentHashMap<>();
    private final Clock clock;
    private record Window(long start, int count) {}

    public ApiKeyRateLimiter() { this(Clock.systemUTC()); }
    ApiKeyRateLimiter(Clock clock) { this.clock = clock; }

    /** Returns zero when accepted, otherwise seconds until the next window. */
    public long acquire(long id) {
        long now = clock.millis();
        counters.entrySet().removeIf(entry -> now - entry.getValue().start() >= HOUR);
        Window window = counters.compute(id, (key, old) ->
                old == null || now - old.start() >= HOUR ? new Window(now, 1)
                : new Window(old.start(), Math.min(old.count() + 1, 1001)));
        return window.count() <= 1000 ? 0 : Math.max(1, (HOUR - (now - window.start()) + 999) / 1000);
    }
}
