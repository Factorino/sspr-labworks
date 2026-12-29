package ru.ulstu.sspr.domain.service;

import java.util.Locale;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;

/**
 * Variant 10 domain algorithm: minimum element strictly below the main diagonal (row > column).
 */
public final class MatrixDiagonalService {
    private static final int FIRST_ROW_BELOW_DIAGONAL = 1;
    private static final int INITIAL_INDEX = -1;

    private static final String ERR_NULL_MATRIX = "Matrix must not be null";
    private static final String ERR_NO_ELEMENTS_BELOW_DIAGONAL_FORMAT =
            "Matrix of size %dx%d has no elements below the main diagonal";

    public MinBelowDiagonalResult findMinBelowMainDiagonal(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        int rows = matrix.rows();
        int cols = matrix.cols();

        boolean found = false;
        double minVal = Double.POSITIVE_INFINITY;
        int minRow = INITIAL_INDEX;
        int minCol = INITIAL_INDEX;
        int checked = 0;

        for (int i = FIRST_ROW_BELOW_DIAGONAL; i < rows; i++) {
            int maxCol = Math.min(i - 1, cols - 1);
            for (int j = 0; j <= maxCol; j++) {
                double current = matrix.get(i, j);
                checked++;
                if (!found || current < minVal) {
                    found = true;
                    minVal = current;
                    minRow = i;
                    minCol = j;
                }
            }
        }

        if (!found) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_NO_ELEMENTS_BELOW_DIAGONAL_FORMAT, rows, cols)
            );
        }

        return new MinBelowDiagonalResult(minVal, minRow, minCol, checked);
    }
}
