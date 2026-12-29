package ru.ulstu.sspr.domain.model;

import java.util.Locale;

/**
 * Package-private validation helpers shared by matrix implementations.
 */
final class MatrixValidation {
    private static final String ERR_NON_POSITIVE_DIMENSIONS = "Matrix dimensions must be positive";
    private static final String ERR_NULL_ROW_ORDER = "Row order array must not be null";
    private static final String ERR_ROW_ORDER_LENGTH_FORMAT =
            "Row order length (%d) must match matrix row count (%d)";
    private static final String ERR_ROW_INDEX_OUT_OF_RANGE_FORMAT =
            "Row index %d is out of bounds for %d rows";
    private static final String ERR_DUPLICATE_ROW_INDEX_FORMAT =
            "Row order contains duplicate row index: %d";
    private static final String ERR_INDEX_OUT_OF_BOUNDS_FORMAT =
            "Index [%d][%d] is out of bounds for %dx%d matrix";

    private MatrixValidation() {
    }

    static void requirePositiveDimensions(int rows, int cols) {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_DIMENSIONS);
        }
    }

    static void requireValidRowIndex(int row, int rows) {
        if (row < 0 || row >= rows) {
            throw new IndexOutOfBoundsException(
                    String.format(Locale.ROOT, ERR_ROW_INDEX_OUT_OF_RANGE_FORMAT, row, rows)
            );
        }
    }

    static void requireValidCellIndex(int row, int col, int rows, int cols) {
        if (row < 0 || row >= rows || col < 0 || col >= cols) {
            throw new IndexOutOfBoundsException(
                    String.format(Locale.ROOT, ERR_INDEX_OUT_OF_BOUNDS_FORMAT, row, col, rows, cols)
            );
        }
    }

    static void requireValidRowOrder(int[] rowOrder, int expectedRows) {
        if (rowOrder == null) {
            throw new IllegalArgumentException(ERR_NULL_ROW_ORDER);
        }
        if (rowOrder.length != expectedRows) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_ROW_ORDER_LENGTH_FORMAT, rowOrder.length, expectedRows)
            );
        }

        boolean[] seen = new boolean[expectedRows];
        for (int rowIndex : rowOrder) {
            if (rowIndex < 0 || rowIndex >= expectedRows) {
                throw new IllegalArgumentException(
                        String.format(Locale.ROOT, ERR_ROW_INDEX_OUT_OF_RANGE_FORMAT, rowIndex, expectedRows)
                );
            }
            if (seen[rowIndex]) {
                throw new IllegalArgumentException(
                        String.format(Locale.ROOT, ERR_DUPLICATE_ROW_INDEX_FORMAT, rowIndex)
                );
            }
            seen[rowIndex] = true;
        }
    }
}
