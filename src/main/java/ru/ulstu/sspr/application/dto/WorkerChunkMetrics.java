package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Summary metrics for one remote worker node inside a distributed SOA run.
 */
public record WorkerChunkMetrics(
        String workerEndpoint,
        String workerNodeId,
        int rowsSorted,
        long workerSortNanos,
        long roundTripNanos
) {
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    private static final String ERR_NULL_FIELD = "Worker metrics identifiers must not be null";
    private static final String ERR_INVALID_METRIC = "Worker metrics values must not be negative";

    public WorkerChunkMetrics {
        Objects.requireNonNull(workerEndpoint, ERR_NULL_FIELD);
        Objects.requireNonNull(workerNodeId, ERR_NULL_FIELD);
        if (rowsSorted < 0 || workerSortNanos < 0L || roundTripNanos < 0L) {
            throw new IllegalArgumentException(ERR_INVALID_METRIC);
        }
    }

    public double workerSortMillis() {
        return workerSortNanos / NANOS_PER_MILLI;
    }

    public double roundTripMillis() {
        return roundTripNanos / NANOS_PER_MILLI;
    }
}
