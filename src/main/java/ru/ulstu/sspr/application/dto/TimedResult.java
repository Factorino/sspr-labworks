package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Result of a timed operation measured with a monotonic nanosecond clock.
 *
 * @param <T> result payload type
 */
public record TimedResult<T>(
        String label,
        T value,
        long elapsedNanos
) {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private static final String ERR_BLANK_LABEL = "label must not be blank";
    private static final String ERR_NEGATIVE_NANOS = "elapsedNanos must not be negative";

    public TimedResult {
        Objects.requireNonNull(label, ERR_BLANK_LABEL);
        if (label.isBlank()) {
            throw new IllegalArgumentException(ERR_BLANK_LABEL);
        }
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_NANOS);
        }
    }

    public double elapsedMillis() {
        return elapsedNanos / NANOS_PER_MILLISECOND;
    }

    public double elapsedSeconds() {
        return elapsedNanos / NANOS_PER_SECOND;
    }
}
