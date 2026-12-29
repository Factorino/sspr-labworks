package ru.ulstu.sspr.application.dto;

import java.nio.file.Path;
import java.util.Objects;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Request DTO for saving a matrix to a plain-text file.
 */
public record SaveMatrixRequest(
        Matrix matrix,
        Path targetFile
) {
    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NULL_TARGET = "targetFile must not be null";

    public SaveMatrixRequest {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        Objects.requireNonNull(targetFile, ERR_NULL_TARGET);
    }
}
