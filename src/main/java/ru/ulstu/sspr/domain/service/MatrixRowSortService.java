package ru.ulstu.sspr.domain.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Variant 20 domain algorithm: stably sorts matrix rows in ascending order of
 * their first elements and provides reusable merge primitives for parallel and
 * distributed sorting labs.
 */
public final class MatrixRowSortService {
    private static final int INSERTION_SORT_THRESHOLD = 16;

    private static final String ERR_NULL_MATRIX = "Matrix must not be null";
    private static final String ERR_NULL_FIRST_ELEMENTS = "firstElements must not be null";
    private static final String ERR_NULL_ROWS = "rows must not be null";
    private static final String ERR_NULL_ORDER = "order and buffer arrays must not be null";
    private static final String ERR_EMPTY_ROW = "Every row must contain at least one element";
    private static final String ERR_NULL_RUNS = "Sorted runs list must not be null";
    private static final String ERR_NULL_CHUNKS = "Sorted row chunks list must not be null";
    private static final String ERR_INVALID_RANGE_FORMAT =
            "Invalid range [%d, %d) for length %d";

    public Matrix sortRowsByFirstElement(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }
        if (matrix.rows() <= 1) {
            return matrix;
        }

        int[] sortedOrder = computeSortedRowOrder(matrix);

        return matrix.reorderRows(sortedOrder);
    }

    public int[] computeSortedRowOrder(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        return computeSortedRowOrder(matrix.firstColumn());
    }

    public int[] computeSortedRowOrder(double[] firstElements) {
        if (firstElements == null) {
            throw new IllegalArgumentException(ERR_NULL_FIRST_ELEMENTS);
        }

        int count = firstElements.length;
        int[] order = new int[count];
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        if (count <= 1) {
            return order;
        }

        int[] buffer = new int[count];
        sortRowOrderRange(firstElements, order, buffer, 0, count);

        return order;
    }

    public void sortRowOrderRange(
            double[] firstElements,
            int[] order,
            int[] buffer,
            int fromInclusive,
            int toExclusive
    ) {
        if (firstElements == null) {
            throw new IllegalArgumentException(ERR_NULL_FIRST_ELEMENTS);
        }
        if (order == null || buffer == null) {
            throw new IllegalArgumentException(ERR_NULL_ORDER);
        }
        validateRange(fromInclusive, toExclusive, order.length);

        int length = toExclusive - fromInclusive;
        if (length <= 1) {
            return;
        }
        if (length <= INSERTION_SORT_THRESHOLD) {
            insertionSortOrderRange(firstElements, order, fromInclusive, toExclusive);
            return;
        }

        int mid = fromInclusive + (length >>> 1);
        sortRowOrderRange(firstElements, order, buffer, fromInclusive, mid);
        sortRowOrderRange(firstElements, order, buffer, mid, toExclusive);
        mergeSortedRowOrders(firstElements, order, buffer, fromInclusive, mid, toExclusive);
    }

    public void mergeSortedRowOrders(
            double[] firstElements,
            int[] order,
            int[] buffer,
            int left,
            int mid,
            int right
    ) {
        int i = left;
        int j = mid;
        int k = left;

        while (i < mid && j < right) {
            if (Double.compare(firstElements[order[i]], firstElements[order[j]]) <= 0) {
                buffer[k++] = order[i++];
            } else {
                buffer[k++] = order[j++];
            }
        }
        while (i < mid) {
            buffer[k++] = order[i++];
        }
        while (j < right) {
            buffer[k++] = order[j++];
        }

        System.arraycopy(buffer, left, order, left, right - left);
    }

    public int[] mergeSortedRuns(double[] firstElements, List<int[]> sortedRuns) {
        if (firstElements == null) {
            throw new IllegalArgumentException(ERR_NULL_FIRST_ELEMENTS);
        }
        if (sortedRuns == null) {
            throw new IllegalArgumentException(ERR_NULL_RUNS);
        }

        List<int[]> nonEmpty = new ArrayList<>();
        for (int[] run : sortedRuns) {
            if (run != null && run.length > 0) {
                nonEmpty.add(run);
            }
        }
        if (nonEmpty.isEmpty()) {
            return new int[0];
        }

        while (nonEmpty.size() > 1) {
            List<int[]> nextRound = new ArrayList<>((nonEmpty.size() + 1) / 2);
            for (int i = 0; i < nonEmpty.size(); i += 2) {
                if (i + 1 < nonEmpty.size()) {
                    nextRound.add(mergeTwoOrderRuns(firstElements, nonEmpty.get(i), nonEmpty.get(i + 1)));
                } else {
                    nextRound.add(nonEmpty.get(i));
                }
            }
            nonEmpty = nextRound;
        }

        return Arrays.copyOf(nonEmpty.get(0), nonEmpty.get(0).length);
    }

    public void sortRowsInPlace(double[][] rows) {
        validateRawRows(rows);
        if (rows.length <= 1) {
            return;
        }

        double[][] buffer = new double[rows.length][];
        sortRowsRangeInPlace(rows, buffer, 0, rows.length);
    }

    public void sortRowsRangeInPlace(
            double[][] rows,
            double[][] buffer,
            int fromInclusive,
            int toExclusive
    ) {
        if (rows == null || buffer == null) {
            throw new IllegalArgumentException(ERR_NULL_ROWS);
        }
        validateRange(fromInclusive, toExclusive, rows.length);

        int length = toExclusive - fromInclusive;
        if (length <= 1) {
            return;
        }
        if (length <= INSERTION_SORT_THRESHOLD) {
            insertionSortRowsRange(rows, fromInclusive, toExclusive);
            return;
        }

        int mid = fromInclusive + (length >>> 1);
        sortRowsRangeInPlace(rows, buffer, fromInclusive, mid);
        sortRowsRangeInPlace(rows, buffer, mid, toExclusive);
        mergeSortedRows(rows, buffer, fromInclusive, mid, toExclusive);
    }

    public void mergeSortedRows(
            double[][] rows,
            double[][] buffer,
            int left,
            int mid,
            int right
    ) {
        int i = left;
        int j = mid;
        int k = left;

        while (i < mid && j < right) {
            if (Double.compare(rows[i][0], rows[j][0]) <= 0) {
                buffer[k++] = rows[i++];
            } else {
                buffer[k++] = rows[j++];
            }
        }
        while (i < mid) {
            buffer[k++] = rows[i++];
        }
        while (j < right) {
            buffer[k++] = rows[j++];
        }

        System.arraycopy(buffer, left, rows, left, right - left);
    }

    public double[][] mergeSortedRowChunks(List<double[][]> sortedChunks) {
        if (sortedChunks == null) {
            throw new IllegalArgumentException(ERR_NULL_CHUNKS);
        }

        List<double[][]> nonEmpty = new ArrayList<>();
        for (double[][] chunk : sortedChunks) {
            if (chunk != null && chunk.length > 0) {
                validateRawRows(chunk);
                nonEmpty.add(chunk);
            }
        }
        if (nonEmpty.isEmpty()) {
            return new double[0][];
        }

        while (nonEmpty.size() > 1) {
            List<double[][]> nextRound = new ArrayList<>((nonEmpty.size() + 1) / 2);
            for (int i = 0; i < nonEmpty.size(); i += 2) {
                if (i + 1 < nonEmpty.size()) {
                    nextRound.add(mergeTwoRowChunks(nonEmpty.get(i), nonEmpty.get(i + 1)));
                } else {
                    nextRound.add(nonEmpty.get(i));
                }
            }
            nonEmpty = nextRound;
        }

        double[][] merged = nonEmpty.get(0);
        return Arrays.copyOf(merged, merged.length);
    }

    public boolean isSortedByFirstElement(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        for (int i = 1; i < matrix.rows(); i++) {
            if (Double.compare(matrix.firstElement(i - 1), matrix.firstElement(i)) > 0) {
                return false;
            }
        }
        return true;
    }

    public boolean isSortedByFirstElement(double[][] rows) {
        validateRawRows(rows);

        for (int i = 1; i < rows.length; i++) {
            if (Double.compare(rows[i - 1][0], rows[i][0]) > 0) {
                return false;
            }
        }
        return true;
    }

    private static void insertionSortOrderRange(
            double[] firstElements,
            int[] order,
            int fromInclusive,
            int toExclusive
    ) {
        for (int i = fromInclusive + 1; i < toExclusive; i++) {
            int currentIndex = order[i];
            double currentKey = firstElements[currentIndex];
            int j = i - 1;
            while (j >= fromInclusive && Double.compare(firstElements[order[j]], currentKey) > 0) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = currentIndex;
        }
    }

    private static void insertionSortRowsRange(double[][] rows, int fromInclusive, int toExclusive) {
        for (int i = fromInclusive + 1; i < toExclusive; i++) {
            double[] currentRow = rows[i];
            double currentKey = currentRow[0];
            int j = i - 1;
            while (j >= fromInclusive && Double.compare(rows[j][0], currentKey) > 0) {
                rows[j + 1] = rows[j];
                j--;
            }
            rows[j + 1] = currentRow;
        }
    }

    private static int[] mergeTwoOrderRuns(double[] firstElements, int[] leftRun, int[] rightRun) {
        int[] merged = new int[leftRun.length + rightRun.length];
        int i = 0;
        int j = 0;
        int k = 0;

        while (i < leftRun.length && j < rightRun.length) {
            if (Double.compare(firstElements[leftRun[i]], firstElements[rightRun[j]]) <= 0) {
                merged[k++] = leftRun[i++];
            } else {
                merged[k++] = rightRun[j++];
            }
        }
        while (i < leftRun.length) {
            merged[k++] = leftRun[i++];
        }
        while (j < rightRun.length) {
            merged[k++] = rightRun[j++];
        }

        return merged;
    }

    private static double[][] mergeTwoRowChunks(double[][] leftChunk, double[][] rightChunk) {
        double[][] merged = new double[leftChunk.length + rightChunk.length][];
        int i = 0;
        int j = 0;
        int k = 0;

        while (i < leftChunk.length && j < rightChunk.length) {
            if (Double.compare(leftChunk[i][0], rightChunk[j][0]) <= 0) {
                merged[k++] = leftChunk[i++];
            } else {
                merged[k++] = rightChunk[j++];
            }
        }
        while (i < leftChunk.length) {
            merged[k++] = leftChunk[i++];
        }
        while (j < rightChunk.length) {
            merged[k++] = rightChunk[j++];
        }

        return merged;
    }

    private static void validateRawRows(double[][] rows) {
        if (rows == null) {
            throw new IllegalArgumentException(ERR_NULL_ROWS);
        }
        for (double[] row : rows) {
            if (row == null || row.length == 0) {
                throw new IllegalArgumentException(ERR_EMPTY_ROW);
            }
        }
    }

    private static void validateRange(int fromInclusive, int toExclusive, int length) {
        if (fromInclusive < 0 || toExclusive > length || fromInclusive > toExclusive) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_RANGE_FORMAT, fromInclusive, toExclusive, length)
            );
        }
    }
}
