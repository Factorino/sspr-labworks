package ru.ulstu.sspr.application.dto;

/**
 * Timing summary in nanoseconds for an Apache Ignite distributed benchmark run.
 */
public record GridTimingDto(
        long generationNanos,
        long distributedNanos,
        long sequentialBaselineNanos
) {
    private static final String ERR_NEGATIVE_TIMING = "Timing metrics must not be negative";

    public GridTimingDto {
        if (generationNanos < 0L || distributedNanos < 0L || sequentialBaselineNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
    }
}
