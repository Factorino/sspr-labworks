package ru.ulstu.sspr.application.dto;

/**
 * Matrix shape metadata included in SOA benchmark responses.
 */
public record MatrixShapeDto(
        int rows,
        int cols,
        boolean fractional
) {
    private static final String ERR_INVALID_SHAPE = "Matrix dimensions must be positive";

    public MatrixShapeDto {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_INVALID_SHAPE);
        }
    }
}
