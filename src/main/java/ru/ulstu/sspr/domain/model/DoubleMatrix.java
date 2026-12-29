package ru.ulstu.sspr.domain.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable in-memory matrix backed by {@code double[][]} rows.
 */
public final class DoubleMatrix implements Matrix {
    private static final String ERR_EMPTY_ROWS = "Matrix must contain at least one row";
    private static final String ERR_EMPTY_COLUMNS = "Matrix must contain at least one column";
    private static final String ERR_RAGGED_ROWS = "All matrix rows must have the same length";
    private static final String ERR_NON_FINITE_ELEMENT = "Matrix elements must be finite numbers";
    private static final String ERR_NULL_POPULATOR = "rowPopulator must not be null";

    private final double[][] data;
    private final int rows;
    private final int cols;
    private final boolean fractional;

    public DoubleMatrix(double[][] values) {
        this(values, true);
    }

    public DoubleMatrix(double[][] values, boolean fractional) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_ROWS);
        }
        if (values[0] == null || values[0].length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_COLUMNS);
        }

        int expectedCols = values[0].length;
        double[][] copy = new double[values.length][];
        for (int i = 0; i < values.length; i++) {
            double[] sourceRow = values[i];
            if (sourceRow == null || sourceRow.length != expectedCols) {
                throw new IllegalArgumentException(ERR_RAGGED_ROWS);
            }
            for (int j = 0; j < expectedCols; j++) {
                if (!Double.isFinite(sourceRow[j])) {
                    throw new IllegalArgumentException(ERR_NON_FINITE_ELEMENT);
                }
            }
            copy[i] = Arrays.copyOf(sourceRow, expectedCols);
        }

        this.data = copy;
        this.rows = values.length;
        this.cols = expectedCols;
        this.fractional = fractional;
    }

    private DoubleMatrix(double[][] trustedData, int rows, int cols, boolean fractional) {
        this.data = trustedData;
        this.rows = rows;
        this.cols = cols;
        this.fractional = fractional;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DoubleMatrix other)) {
            return false;
        }
        return this.rows == other.rows
                && this.cols == other.cols
                && this.fractional == other.fractional
                && Arrays.deepEquals(this.data, other.data);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(rows, cols, fractional);
        return 31 * result + Arrays.deepHashCode(data);
    }

    public static DoubleMatrix build(int rows, int cols, boolean fractional, RowPopulator rowPopulator) {
        MatrixValidation.requirePositiveDimensions(rows, cols);
        Objects.requireNonNull(rowPopulator, ERR_NULL_POPULATOR);

        double[][] rowsData = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            double[] row = rowsData[i];
            rowPopulator.populate(i, row);
            for (int j = 0; j < cols; j++) {
                if (!Double.isFinite(row[j])) {
                    throw new IllegalArgumentException(ERR_NON_FINITE_ELEMENT);
                }
            }
        }

        return new DoubleMatrix(rowsData, rows, cols, fractional);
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
        return fractional;
    }

    @Override
    public double get(int row, int col) {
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
        return Arrays.copyOf(data[row], cols);
    }

    @Override
    public DoubleMatrix copy() {
        double[][] deepCopy = new double[rows][];
        for (int i = 0; i < rows; i++) {
            deepCopy[i] = Arrays.copyOf(data[i], cols);
        }
        return new DoubleMatrix(deepCopy, rows, cols, fractional);
    }

    @Override
    public DoubleMatrix reorderRows(int[] rowOrder) {
        MatrixValidation.requireValidRowOrder(rowOrder, rows);

        double[][] reordered = new double[rows][];
        for (int i = 0; i < rows; i++) {
            reordered[i] = data[rowOrder[i]];
        }

        return new DoubleMatrix(reordered, rows, cols, fractional);
    }

    /**
     * Populates a single pre-allocated matrix row during zero-copy construction.
     */
    @FunctionalInterface
    public interface RowPopulator {
        void populate(int rowIndex, double[] rowBuffer);
    }
}
