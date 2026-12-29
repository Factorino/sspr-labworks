package ru.ulstu.sspr.application.dto;

import java.util.Objects;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Parameters for benchmarking single-threaded and Java Concurrency row sorters.
 */
public record BenchmarkComparisonRequest(
        MatrixGenerationSpec spec,
        int threads,
        int warmupRuns
) {
    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_NON_POSITIVE_THREADS = "threads must be positive";
    private static final String ERR_NEGATIVE_WARMUP = "warmupRuns must not be negative";

    public BenchmarkComparisonRequest {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        if (threads <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_THREADS);
        }
        if (warmupRuns < 0) {
            throw new IllegalArgumentException(ERR_NEGATIVE_WARMUP);
        }
    }
}
