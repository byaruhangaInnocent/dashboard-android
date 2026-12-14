package com.ebos.dashboard.sync;

import java.util.Random;

/** Exponential backoff with jitter for operations that failed for transient server reasons. */
public final class RetryPolicy {

    private final long baseMs;
    private final long maxMs;
    private final int maxAttempts;
    private final double jitter;
    private final Random random;

    public RetryPolicy(long baseMs, long maxMs, int maxAttempts, double jitter, Random random) {
        this.baseMs = baseMs;
        this.maxMs = maxMs;
        this.maxAttempts = maxAttempts;
        this.jitter = jitter;
        this.random = random;
    }

    public static RetryPolicy defaults() {
        return new RetryPolicy(30_000L, 6L * 60 * 60 * 1000, 12, 0.2, new Random());
    }

    /** @param attempt number of attempts made so far (1 after the first failure). */
    public long nextDelayMs(int attempt, long retryAfterSeconds) {
        int shift = Math.min(Math.max(attempt - 1, 0), 30);
        long exp = baseMs * (1L << shift);
        if (exp <= 0 || exp > maxMs) {
            exp = maxMs;
        }
        double factor = 1.0 + (random.nextDouble() * 2 - 1) * jitter;
        long delay = Math.min(maxMs, (long) (exp * factor));
        if (retryAfterSeconds > 0) {
            delay = Math.max(delay, retryAfterSeconds * 1000L);
        }
        return delay;
    }

    public boolean isExhausted(int attempt) {
        return attempt >= maxAttempts;
    }
}
