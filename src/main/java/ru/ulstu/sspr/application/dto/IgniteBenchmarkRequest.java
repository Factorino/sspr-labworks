package ru.ulstu.sspr.application.dto;

import java.util.Objects;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Request DTO configuring an Apache Ignite distributed row-sorting benchmark.
 */
public record IgniteBenchmarkRequest(
        MatrixGenerationSpec spec,
        int partitions,
        boolean compareSequential
) {
    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_NEGATIVE_PARTITIONS = "partitions must not be negative";

    public IgniteBenchmarkRequest {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        if (partitions < 0) {
            throw new IllegalArgumentException(ERR_NEGATIVE_PARTITIONS);
        }
    }
}
