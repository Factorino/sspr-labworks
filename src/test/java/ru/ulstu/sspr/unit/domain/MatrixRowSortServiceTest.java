package ru.ulstu.sspr.unit.domain;

import java.util.List;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixRowSortServiceTest {
    private static final double EPSILON = 1e-9;

    private final MatrixRowSortService sortService = new MatrixRowSortService();
    private final MatrixGenerator generator = new MatrixGenerator();

    @Test
    void sortsRowsByAscendingFirstElementsAndPreservesEntireRows() {
        Matrix input = new DoubleMatrix(new double[][]{
                { 12.5,  1.0,  2.0},
                { -4.25, 9.0,  8.0},
                {  0.0,  5.0,  6.0},
                { -4.5,  7.0,  3.0}
        });

        Matrix sorted = sortService.sortRowsByFirstElement(input);

        assertTrue(sortService.isSortedByFirstElement(sorted));
        assertFalse(sortService.isSortedByFirstElement(input));
        assertArrayEquals(new double[]{-4.5, 7.0, 3.0}, sorted.copyRow(0), EPSILON);
        assertArrayEquals(new double[]{-4.25, 9.0, 8.0}, sorted.copyRow(1), EPSILON);
        assertArrayEquals(new double[]{0.0, 5.0, 6.0}, sorted.copyRow(2), EPSILON);
        assertArrayEquals(new double[]{12.5, 1.0, 2.0}, sorted.copyRow(3), EPSILON);
    }

    @Test
    void preservesRelativeOrderOfRowsWithEqualFirstElements() {
        Matrix input = new IntMatrix(new int[][]{
                {5, 100},
                {2, 200},
                {5, 300},
                {2, 400},
                {5, 500}
        });

        Matrix sorted = sortService.sortRowsByFirstElement(input);

        assertArrayEquals(new double[]{2, 200}, sorted.copyRow(0), EPSILON);
        assertArrayEquals(new double[]{2, 400}, sorted.copyRow(1), EPSILON);
        assertArrayEquals(new double[]{5, 100}, sorted.copyRow(2), EPSILON);
        assertArrayEquals(new double[]{5, 300}, sorted.copyRow(3), EPSILON);
        assertArrayEquals(new double[]{5, 500}, sorted.copyRow(4), EPSILON);
    }

    @Test
    void handlesSingleRowSingleColumnAndAlreadySortedMatrices() {
        Matrix singleRow = new IntMatrix(new int[][]{{7, 8, 9}});
        assertEquals(singleRow, sortService.sortRowsByFirstElement(singleRow));

        Matrix singleCol = new IntMatrix(new int[][]{{9}, {-1}, {4}, {0}});
        Matrix sortedCol = sortService.sortRowsByFirstElement(singleCol);
        assertArrayEquals(new double[]{-1, 0, 4, 9}, sortedCol.firstColumn(), EPSILON);
    }

    @Test
    void sortsLargeMatrixAbove1000x1000Deterministically() {
        Matrix large = generator.generate(MatrixGenerationSpec.square(1_200, -500, 500, false, 2026L));

        Matrix sorted = sortService.sortRowsByFirstElement(large);

        assertEquals(1_200, sorted.rows());
        assertEquals(1_200, sorted.cols());
        assertTrue(sortService.isSortedByFirstElement(sorted));

        double sumBefore = sumFirstColumn(large);
        double sumAfter = sumFirstColumn(sorted);
        assertEquals(sumBefore, sumAfter, EPSILON);
    }

    @Test
    void supportsInPlaceRawRowSortAndChunkMergingForParallelAndDistributedLabs() {
        double[][] chunkA = {
                {10.0, 1.0},
                {-2.0, 2.0},
                {3.0, 3.0}
        };
        double[][] chunkB = {
                {3.0, 4.0},
                {-5.0, 5.0},
                {8.0, 6.0}
        };

        sortService.sortRowsInPlace(chunkA);
        sortService.sortRowsInPlace(chunkB);
        double[][] merged = sortService.mergeSortedRowChunks(List.of(chunkA, chunkB));

        assertTrue(sortService.isSortedByFirstElement(merged));
        assertEquals(6, merged.length);
        assertArrayEquals(new double[]{-5.0, 5.0}, merged[0], EPSILON);
        assertArrayEquals(new double[]{-2.0, 2.0}, merged[1], EPSILON);
        assertArrayEquals(new double[]{3.0, 3.0}, merged[2], EPSILON);
        assertArrayEquals(new double[]{3.0, 4.0}, merged[3], EPSILON);
        assertArrayEquals(new double[]{8.0, 6.0}, merged[4], EPSILON);
        assertArrayEquals(new double[]{10.0, 1.0}, merged[5], EPSILON);
    }

    @Test
    void mergesSortedOrderRunsStably() {
        double[] keys = {4.0, 1.0, 4.0, 2.0, 1.0};
        int[] run1 = {1, 0};
        int[] run2 = {4, 3, 2};

        int[] merged = sortService.mergeSortedRuns(keys, List.of(run1, run2));

        assertArrayEquals(new int[]{1, 4, 3, 0, 2}, merged);
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(IllegalArgumentException.class, () -> sortService.sortRowsByFirstElement(null));
        assertThrows(IllegalArgumentException.class, () -> sortService.computeSortedRowOrder((double[]) null));
        assertThrows(IllegalArgumentException.class, () -> sortService.sortRowsInPlace(null));
        assertThrows(IllegalArgumentException.class, () -> sortService.sortRowsInPlace(new double[][]{{}}));
    }

    private static double sumFirstColumn(Matrix matrix) {
        double sum = 0.0;
        for (int i = 0; i < matrix.rows(); i++) {
            sum += matrix.firstElement(i);
        }
        return sum;
    }
}
