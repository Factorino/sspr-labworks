package ru.ulstu.sspr.application.dto;

/**
 * Nanosecond timing metrics collected during a distributed MPI sort run.
 */
public record MpiTimingMetrics(
        long generationNanos,
        long localSortNanos,
        long totalMpiNanos,
        long sequentialBaselineNanos
) {
    private static final String ERR_NEGATIVE_TIMING = "Timing metrics must not be negative";

    public MpiTimingMetrics {
        if (generationNanos < 0L || localSortNanos < 0L
                || totalMpiNanos < 0L || sequentialBaselineNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
    }
}
