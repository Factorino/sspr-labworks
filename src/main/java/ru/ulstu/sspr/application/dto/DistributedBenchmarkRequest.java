package ru.ulstu.sspr.application.dto;

import java.util.List;
import java.util.Objects;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Request DTO triggering a distributed Spring Boot SOA benchmark run.
 */
public record DistributedBenchmarkRequest(
        MatrixGenerationSpec spec,
        List<String> workerEndpoints,
        boolean compareSequential
) {
    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_EMPTY_WORKERS = "workerEndpoints must contain at least one worker URL";

    public DistributedBenchmarkRequest {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        Objects.requireNonNull(workerEndpoints, ERR_EMPTY_WORKERS);
        if (workerEndpoints.isEmpty()) {
            throw new IllegalArgumentException(ERR_EMPTY_WORKERS);
        }
        workerEndpoints = List.copyOf(workerEndpoints);
    }
}
