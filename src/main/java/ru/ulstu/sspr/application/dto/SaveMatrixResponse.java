package ru.ulstu.sspr.application.dto;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Result DTO describing a completed matrix text-file export.
 */
public record SaveMatrixResponse(
        Path targetFile,
        int rowsWritten,
        long bytesWritten,
        long elapsedNanos
) {
    private static final String ERR_NULL_TARGET = "targetFile must not be null";
    private static final String ERR_NEGATIVE_VALUE = "Save metrics must not be negative";

    public SaveMatrixResponse {
        Objects.requireNonNull(targetFile, ERR_NULL_TARGET);
        if (rowsWritten < 0 || bytesWritten < 0L || elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_VALUE);
        }
    }
}
