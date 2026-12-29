package ru.ulstu.sspr.application.dto;

/**
 * Matrix shape metadata for Ignite distributed benchmark summaries.
 */
public record GridMatrixShapeDto(
        int rows,
        int cols,
        boolean fractional
) {
    private static final String ERR_INVALID_SHAPE = "Matrix dimensions must be positive";

    public GridMatrixShapeDto {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_INVALID_SHAPE);
        }
    }
}
