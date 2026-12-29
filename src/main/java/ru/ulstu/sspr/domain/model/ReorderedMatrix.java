package ru.ulstu.sspr.domain.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Lightweight {@link Matrix} view exposing rows of a delegate matrix in a
 * custom permutation without duplicating element storage.
 */
public final class ReorderedMatrix implements Matrix {
    private static final String ERR_NULL_DELEGATE = "delegate must not be null";

    private final Matrix delegate;
    private final int[] rowOrder;

    private ReorderedMatrix(Matrix delegate, int[] rowOrder) {
        this.delegate = delegate;
        this.rowOrder = rowOrder;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReorderedMatrix other)) {
            return false;
        }
        return delegate.equals(other.delegate) && Arrays.equals(rowOrder, other.rowOrder);
    }

    @Override
    public int hashCode() {
        return 31 * delegate.hashCode() + Arrays.hashCode(rowOrder);
    }

    public static ReorderedMatrix of(Matrix delegate, int[] rowOrder) {
        Objects.requireNonNull(delegate, ERR_NULL_DELEGATE);
        MatrixValidation.requireValidRowOrder(rowOrder, delegate.rows());

        if (delegate instanceof ReorderedMatrix nested) {
            int[] composed = composeOrder(nested.rowOrder, rowOrder);
            return new ReorderedMatrix(nested.delegate, composed);
        }

        return new ReorderedMatrix(delegate, Arrays.copyOf(rowOrder, rowOrder.length));
    }

    private static int[] composeOrder(int[] baseOrder, int[] nextOrder) {
        int[] composed = new int[nextOrder.length];
        for (int i = 0; i < nextOrder.length; i++) {
            composed[i] = baseOrder[nextOrder[i]];
        }
        return composed;
    }

    @Override
    public int rows() {
        return delegate.rows();
    }

    @Override
    public int cols() {
        return delegate.cols();
    }

    @Override
    public boolean isFractional() {
        return delegate.isFractional();
    }

    @Override
    public double get(int row, int col) {
        MatrixValidation.requireValidCellIndex(row, col, rows(), cols());
        return delegate.get(rowOrder[row], col);
    }

    @Override
    public double firstElement(int row) {
        MatrixValidation.requireValidRowIndex(row, rows());
        return delegate.firstElement(rowOrder[row]);
    }

    @Override
    public double[] copyRow(int row) {
        MatrixValidation.requireValidRowIndex(row, rows());
        return delegate.copyRow(rowOrder[row]);
    }

    @Override
    public Matrix copy() {
        return new ReorderedMatrix(delegate.copy(), Arrays.copyOf(rowOrder, rowOrder.length));
    }

    @Override
    public Matrix reorderRows(int[] nextRowOrder) {
        return of(this, nextRowOrder);
    }

    public int[] rowOrder() {
        return Arrays.copyOf(rowOrder, rowOrder.length);
    }
}
