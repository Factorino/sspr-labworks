package ru.ulstu.sspr.domain.model;

/**
 * Read-only rectangular numeric matrix abstraction supporting both compact
 * in-memory and scalable external/reordered representations for large sizes.
 */
public interface Matrix {
    int rows();

    int cols();

    boolean isFractional();

    double get(int row, int col);

    double[] copyRow(int row);

    Matrix copy();

    Matrix reorderRows(int[] rowOrder);

    default long elementCount() {
        return (long) rows() * cols();
    }

    default double firstElement(int row) {
        return get(row, 0);
    }

    default double[] firstColumn() {
        int rowCount = rows();
        double[] column = new double[rowCount];
        for (int i = 0; i < rowCount; i++) {
            column[i] = firstElement(i);
        }
        return column;
    }

    default double[][] toDoubleArray() {
        int rowCount = rows();
        double[][] result = new double[rowCount][];
        for (int i = 0; i < rowCount; i++) {
            result[i] = copyRow(i);
        }
        return result;
    }
}
