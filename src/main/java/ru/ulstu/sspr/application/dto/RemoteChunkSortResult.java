package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Result returned by an asynchronous remote worker chunk-sort call.
 */
public record RemoteChunkSortResult(
        String workerEndpoint,
        String workerNodeId,
        double[][] sortedRows,
        long workerSortNanos,
        long roundTripNanos
) {
    private static final String ERR_NULL_FIELD = "Worker result fields must not be null";
    private static final String ERR_NEGATIVE_TIMING = "Timing metrics must not be negative";

    public RemoteChunkSortResult {
        Objects.requireNonNull(workerEndpoint, ERR_NULL_FIELD);
        Objects.requireNonNull(workerNodeId, ERR_NULL_FIELD);
        Objects.requireNonNull(sortedRows, ERR_NULL_FIELD);
        if (workerSortNanos < 0L || roundTripNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
    }
}
