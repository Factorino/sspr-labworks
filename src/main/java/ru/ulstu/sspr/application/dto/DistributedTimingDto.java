package ru.ulstu.sspr.application.dto;

/**
 * Timing summary in nanoseconds and milliseconds for a distributed SOA run.
 */
public record DistributedTimingDto(
        long generationNanos,
        long distributedNanos,
        long sequentialBaselineNanos
) {
    private static final double NANOS_PER_MILLI = 1_000_000.0;
    private static final String ERR_NEGATIVE_TIMING = "Timing metrics must not be negative";

    public DistributedTimingDto {
        if (generationNanos < 0L || distributedNanos < 0L || sequentialBaselineNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
    }

    public double getGenerationMillis() {
        return generationNanos / NANOS_PER_MILLI;
    }

    public double getDistributedMillis() {
        return distributedNanos / NANOS_PER_MILLI;
    }

    public double getSequentialBaselineMillis() {
        return sequentialBaselineNanos / NANOS_PER_MILLI;
    }
}
