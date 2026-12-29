package ru.ulstu.sspr.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * Aggregated SOA benchmark response returned by the coordinator service.
 */
public record DistributedBenchmarkResponse(
        MatrixShapeDto matrix,
        DistributedTimingDto timing,
        boolean sortedValid,
        boolean matchesSequential,
        List<WorkerChunkMetrics> workers
) {
    private static final String ERR_NULL_FIELD = "Response fields must not be null";

    public DistributedBenchmarkResponse {
        Objects.requireNonNull(matrix, ERR_NULL_FIELD);
        Objects.requireNonNull(timing, ERR_NULL_FIELD);
        Objects.requireNonNull(workers, ERR_NULL_FIELD);
        workers = List.copyOf(workers);
    }
}
