package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Single algorithm measurement inside a concurrency benchmark run.
 */
public record BenchmarkEntry(
        String algorithmName,
        long elapsedNanos,
        boolean sortedValid,
        boolean matchesBaseline
) {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0;

    private static final String ERR_BLANK_ALGORITHM = "algorithmName must not be blank";
    private static final String ERR_NEGATIVE_NANOS = "elapsedNanos must not be negative";

    public BenchmarkEntry {
        Objects.requireNonNull(algorithmName, ERR_BLANK_ALGORITHM);
        if (algorithmName.isBlank()) {
            throw new IllegalArgumentException(ERR_BLANK_ALGORITHM);
        }
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_NANOS);
        }
    }

    public double elapsedMillis() {
        return elapsedNanos / NANOS_PER_MILLISECOND;
    }
}
