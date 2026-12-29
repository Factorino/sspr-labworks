package ru.ulstu.sspr.domain.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Compact immutable in-memory integer matrix backed by {@code int[][]} rows,
 * halving heap footprint compared to {@link DoubleMatrix} for large integer matrices.
 */
public final class IntMatrix implements Matrix {
    private static final String ERR_EMPTY_ROWS = "Matrix must contain at least one row";
    private static final String ERR_EMPTY_COLUMNS = "Matrix must contain at least one column";
    private static final String ERR_RAGGED_ROWS = "All matrix rows must have the same length";
    private static final String ERR_NULL_POPULATOR = "rowPopulator must not be null";

    private final int[][] data;
    private final int rows;
    private final int cols;

    public IntMatrix(int[][] values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_ROWS);
        }
        if (values[0] == null || values[0].length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_COLUMNS);
        }

        int expectedCols = values[0].length;
        int[][] copy = new int[values.length][];
        for (int i = 0; i < values.length; i++) {
            int[] sourceRow = values[i];
            if (sourceRow == null || sourceRow.length != expectedCols) {
                throw new IllegalArgumentException(ERR_RAGGED_ROWS);
            }
            copy[i] = Arrays.copyOf(sourceRow, expectedCols);
        }

        this.data = copy;
        this.rows = values.length;
        this.cols = expectedCols;
    }

    private IntMatrix(int[][] trustedData, int rows, int cols) {
        this.data = trustedData;
        this.rows = rows;
        this.cols = cols;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof IntMatrix other)) {
            return false;
        }
        return this.rows == other.rows
                && this.cols == other.cols
                && Arrays.deepEquals(this.data, other.data);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(rows, cols);
        return 31 * result + Arrays.deepHashCode(data);
    }

    public static IntMatrix build(int rows, int cols, RowPopulator rowPopulator) {
        MatrixValidation.requirePositiveDimensions(rows, cols);
        Objects.requireNonNull(rowPopulator, ERR_NULL_POPULATOR);

        int[][] rowsData = new int[rows][cols];
        for (int i = 0; i < rows; i++) {
            rowPopulator.populate(i, rowsData[i]);
        }

        return new IntMatrix(rowsData, rows, cols);
    }

    @Override
    public int rows() {
        return rows;
    }

    @Override
    public int cols() {
        return cols;
    }

    @Override
    public boolean isFractional() {
        return false;
    }

    @Override
    public double get(int row, int col) {
        return getInt(row, col);
    }

    public int getInt(int row, int col) {
        MatrixValidation.requireValidCellIndex(row, col, rows, cols);
        return data[row][col];
    }

    @Override
    public double firstElement(int row) {
        MatrixValidation.requireValidRowIndex(row, rows);
        return data[row][0];
    }

    @Override
    public double[] copyRow(int row) {
        MatrixValidation.requireValidRowIndex(row, rows);

        int[] source = data[row];
        double[] copy = new double[cols];
        for (int j = 0; j < cols; j++) {
            copy[j] = source[j];
        }
        return copy;
    }

    public int[] copyIntRow(int row) {
        MatrixValidation.requireValidRowIndex(row, rows);
        return Arrays.copyOf(data[row], cols);
    }

    @Override
    public IntMatrix copy() {
        int[][] deepCopy = new int[rows][];
        for (int i = 0; i < rows; i++) {
            deepCopy[i] = Arrays.copyOf(data[i], cols);
        }
        return new IntMatrix(deepCopy, rows, cols);
    }

    @Override
    public IntMatrix reorderRows(int[] rowOrder) {
        MatrixValidation.requireValidRowOrder(rowOrder, rows);

        int[][] reordered = new int[rows][];
        for (int i = 0; i < rows; i++) {
            reordered[i] = data[rowOrder[i]];
        }

        return new IntMatrix(reordered, rows, cols);
    }

    /**
     * Populates a single pre-allocated matrix row during zero-copy construction.
     */
    @FunctionalInterface
    public interface RowPopulator {
        void populate(int rowIndex, int[] rowBuffer);
    }
}
