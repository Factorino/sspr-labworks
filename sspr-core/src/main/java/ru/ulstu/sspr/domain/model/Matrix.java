package ru.ulstu.sspr.domain.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/**
 * Immutable rectangular numeric matrix.
 */
public final class Matrix {
    private static final double FRACTIONAL_SCALE = 100.0;

    private static final String ERR_EMPTY_ROWS = "Matrix must contain at least one row";
    private static final String ERR_EMPTY_COLUMNS = "Matrix must contain at least one column";
    private static final String ERR_RAGGED_ROWS = "All matrix rows must have the same length";
    private static final String ERR_NON_FINITE_ELEMENT = "Matrix elements must be finite numbers";
    private static final String ERR_NON_POSITIVE_DIMENSIONS = "Matrix dimensions must be positive";
    private static final String ERR_INVALID_RANGE = "Minimum value must not exceed maximum value";
    private static final String ERR_NO_INTEGERS_IN_RANGE_FORMAT = "No integer values exist in range [%s, %s]";

    private final double[][] data;
    private final int rows;
    private final int cols;

    public Matrix(double[][] values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_ROWS);
        }
        if (values[0] == null || values[0].length == 0) {
            throw new IllegalArgumentException(ERR_EMPTY_COLUMNS);
        }

        int expectedCols = values[0].length;
        double[][] copy = new double[values.length][expectedCols];
        for (int i = 0; i < values.length; i++) {
            if (values[i] == null || values[i].length != expectedCols) {
                throw new IllegalArgumentException(ERR_RAGGED_ROWS);
            }
            for (int j = 0; j < expectedCols; j++) {
                if (!Double.isFinite(values[i][j])) {
                    throw new IllegalArgumentException(ERR_NON_FINITE_ELEMENT);
                }
            }
            copy[i] = Arrays.copyOf(values[i], expectedCols);
        }

        this.data = copy;
        this.rows = values.length;
        this.cols = expectedCols;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Matrix other)) {
            return false;
        }
        return Arrays.deepEquals(this.data, other.data);
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(this.data);
    }

    public static Matrix random(int rows, int cols, double min, double max, boolean fractional, long seed) {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_DIMENSIONS);
        }
        if (min > max) {
            throw new IllegalArgumentException(ERR_INVALID_RANGE);
        }

        Random rng = new Random(seed);
        double[][] values = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                values[i][j] = generateRandomElement(rng, min, max, fractional);
            }
        }

        return new Matrix(values);
    }

    private static double generateRandomElement(Random rng, double min, double max, boolean fractional) {
        if (fractional) {
            double raw = min + (max - min) * rng.nextDouble();
            return Math.round(raw * FRACTIONAL_SCALE) / FRACTIONAL_SCALE;
        }

        int minInt = (int) Math.ceil(min);
        int maxInt = (int) Math.floor(max);
        if (minInt > maxInt) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_NO_INTEGERS_IN_RANGE_FORMAT, min, max));
        }

        return minInt + rng.nextInt(maxInt - minInt + 1);
    }

    public int rows() {
        return rows;
    }

    public int cols() {
        return cols;
    }

    public double get(int row, int col) {
        return data[row][col];
    }

    public double[][] toArray() {
        double[][] copy = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            copy[i] = Arrays.copyOf(data[i], cols);
        }
        return copy;
    }
}
