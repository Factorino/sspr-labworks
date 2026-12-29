package ru.ulstu.sspr.application.dto;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Request DTO for comparing two text-file matrices row by row.
 */
public record CompareFilesRequest(
        Path firstFile,
        Path secondFile
) {
    private static final String ERR_NULL_FIRST = "firstFile must not be null";
    private static final String ERR_NULL_SECOND = "secondFile must not be null";

    public CompareFilesRequest {
        Objects.requireNonNull(firstFile, ERR_NULL_FIRST);
        Objects.requireNonNull(secondFile, ERR_NULL_SECOND);
    }
}
