package ru.ulstu.sspr.application.dto;

import java.util.Objects;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Request DTO configuring a two-process distributed MPI row-sorting run.
 */
public record MpiSortRequest(
        MatrixGenerationSpec spec,
        boolean compareSequential
) {
    private static final String ERR_NULL_SPEC = "spec must not be null";

    public MpiSortRequest {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
    }
}
