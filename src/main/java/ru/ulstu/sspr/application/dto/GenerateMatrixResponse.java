package ru.ulstu.sspr.application.dto;

import java.util.Objects;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Application-level result of generating a large matrix with timing and storage metadata.
 */
public record GenerateMatrixResponse(
        Matrix matrix,
        MatrixStorageMode storageMode,
        long elapsedNanos
) {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0;

    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NULL_STORAGE_MODE = "storageMode must not be null";
    private static final String ERR_NEGATIVE_NANOS = "elapsedNanos must not be negative";

    public GenerateMatrixResponse {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        Objects.requireNonNull(storageMode, ERR_NULL_STORAGE_MODE);
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_NANOS);
        }
    }

    public double elapsedMillis() {
        return elapsedNanos / NANOS_PER_MILLISECOND;
    }
}
