package io.github.jumperonjava.imaginebook.resolvers;

/**
 * When a failed image download may be tried again while its page stays open.
 *
 * <p>The wait doubles with every failure, from {@code baseDelayMillis} up to a minute, and after
 * {@code maxAttempts} failures the address is left alone. That is not the end of it: opening the page
 * again starts the count anew ({@link DownloadManager#request}).
 */
public record RetryPolicy(int maxAttempts, long baseDelayMillis) {
    public static final RetryPolicy DEFAULT = new RetryPolicy(5, 3_000);
    static final long LONGEST_DELAY_MILLIS = 60_000;

    public long delayAfter(int failures) {
        long delay = baseDelayMillis;
        for (int i = 1; i < failures && delay < LONGEST_DELAY_MILLIS; i++) delay *= 2;
        return Math.min(delay, LONGEST_DELAY_MILLIS);
    }

    public boolean mayRetry(int failures, long lastFailureMillis, long nowMillis) {
        if (failures <= 0 || failures >= maxAttempts) {
            return false;
        }
        return nowMillis - lastFailureMillis >= delayAfter(failures);
    }
}
