package ru.ulstu.sspr.application.dto;

/**
 * Matched pair of 1-based row numbers whose full row contents are identical
 * between two matrix text files.
 */
public record RowMatch(
        int firstMatrixRow,
        int secondMatrixRow
) {
    private static final String ERR_NON_POSITIVE_ROW = "Row numbers must be 1-based positive integers";

    public RowMatch {
        if (firstMatrixRow <= 0 || secondMatrixRow <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_ROW);
        }
    }
}
