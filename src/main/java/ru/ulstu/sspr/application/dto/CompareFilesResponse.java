package ru.ulstu.sspr.application.dto;

/**
 * Summary DTO returned upon completion of row-by-row matrix file comparison.
 */
public record CompareFilesResponse(
        int firstFileRows,
        int secondFileRows,
        long matchesFound,
        long elapsedNanos
) {
    private static final String ERR_NEGATIVE_VALUE = "Comparison metrics must not be negative";

    public CompareFilesResponse {
        if (firstFileRows < 0 || secondFileRows < 0 || matchesFound < 0L || elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_VALUE);
        }
    }
}
