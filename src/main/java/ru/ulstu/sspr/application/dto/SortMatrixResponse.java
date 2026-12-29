package ru.ulstu.sspr.application.dto;

import java.util.Objects;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Application-level response DTO for Variant 20 row-sorting execution.
 */
public record SortMatrixResponse(
        Matrix sortedMatrix,
        String algorithmName,
        long elapsedNanos
) {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private static final String ERR_NULL_MATRIX = "sortedMatrix must not be null";
    private static final String ERR_BLANK_ALGORITHM = "algorithmName must not be blank";
    private static final String ERR_NEGATIVE_NANOS = "elapsedNanos must not be negative";

    public SortMatrixResponse {
        Objects.requireNonNull(sortedMatrix, ERR_NULL_MATRIX);
        Objects.requireNonNull(algorithmName, ERR_BLANK_ALGORITHM);
        if (algorithmName.isBlank()) {
            throw new IllegalArgumentException(ERR_BLANK_ALGORITHM);
        }
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_NANOS);
        }
    }

    public static SortMatrixResponse from(TimedResult<Matrix> timedResult) {
        return new SortMatrixResponse(
                timedResult.value(),
                timedResult.label(),
                timedResult.elapsedNanos()
        );
    }

    public double elapsedMillis() {
        return elapsedNanos / NANOS_PER_MILLISECOND;
    }

    public double elapsedSeconds() {
        return elapsedNanos / NANOS_PER_SECOND;
    }
}
