package ru.ulstu.sspr.unit.domain;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.model.ReorderedMatrix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixModelTest {
    private static final double EPSILON = 1e-9;

    @Test
    void doubleMatrixEnforcesImmutabilityAndDefensiveCopies() {
        double[][] source = {
                {3.5, 1.0},
                {-2.25, 4.0}
        };
        DoubleMatrix matrix = new DoubleMatrix(source);
        source[0][0] = 999.0;

        assertEquals(2, matrix.rows());
        assertEquals(2, matrix.cols());
        assertEquals(4L, matrix.elementCount());
        assertTrue(matrix.isFractional());
        assertEquals(3.5, matrix.get(0, 0), EPSILON);

        double[] copiedRow = matrix.copyRow(0);
        copiedRow[0] = -777.0;
        assertEquals(3.5, matrix.get(0, 0), EPSILON);

        DoubleMatrix deepCopy = matrix.copy();
        assertEquals(matrix, deepCopy);
    }

    @Test
    void intMatrixStoresCompactIntegersAndReordersRowsWithoutMutatingOriginal() {
        IntMatrix original = new IntMatrix(new int[][]{
                {10, 20, 30},
                {-5, 1, 2},
                {4, 8, 12}
        });

        IntMatrix reordered = original.reorderRows(new int[]{1, 2, 0});

        assertFalse(original.isFractional());
        assertEquals(10, original.getInt(0, 0));
        assertEquals(-5, reordered.getInt(0, 0));
        assertEquals(4, reordered.getInt(1, 0));
        assertEquals(10, reordered.getInt(2, 0));
        assertArrayEquals(new double[]{-5.0, 4.0, 10.0}, reordered.firstColumn(), EPSILON);
    }

    @Test
    void reorderedMatrixComposesNestedPermutationsWithoutExtraWrapping() {
        Matrix base = new IntMatrix(new int[][]{
                {30, 1},
                {10, 2},
                {20, 3}
        });

        ReorderedMatrix first = ReorderedMatrix.of(base, new int[]{2, 0, 1});
        Matrix second = first.reorderRows(new int[]{2, 0, 1});

        assertEquals(10.0, second.get(0, 0), EPSILON);
        assertEquals(20.0, second.get(1, 0), EPSILON);
        assertEquals(30.0, second.get(2, 0), EPSILON);
        assertArrayEquals(new int[]{1, 2, 0}, ((ReorderedMatrix) second).rowOrder());
    }

    @Test
    void rejectsInvalidDimensionsRaggedRowsNonFiniteValuesAndBadPermutations() {
        assertThrows(IllegalArgumentException.class, () -> new DoubleMatrix(new double[][]{}));
        assertThrows(IllegalArgumentException.class, () -> new DoubleMatrix(new double[][]{{1.0, 2.0}, {3.0}}));
        assertThrows(IllegalArgumentException.class, () -> new DoubleMatrix(new double[][]{{Double.NaN}}));
        assertThrows(IllegalArgumentException.class, () -> new DoubleMatrix(new double[][]{{Double.POSITIVE_INFINITY}}));
        assertThrows(IllegalArgumentException.class, () -> new IntMatrix(new int[][]{}));
        assertThrows(IllegalArgumentException.class, () -> new IntMatrix(new int[][]{{1, 2}, {3}}));

        Matrix matrix = new IntMatrix(new int[][]{{1, 2}, {3, 4}});
        assertThrows(IllegalArgumentException.class, () -> matrix.reorderRows(new int[]{0}));
        assertThrows(IllegalArgumentException.class, () -> matrix.reorderRows(new int[]{0, 0}));
        assertThrows(IllegalArgumentException.class, () -> matrix.reorderRows(new int[]{0, 2}));
        assertThrows(IndexOutOfBoundsException.class, () -> matrix.get(2, 0));
    }

    @Test
    void generationSpecValidatesBoundsAndComputesLargeElementCountWithoutOverflow() {
        MatrixGenerationSpec large = new MatrixGenerationSpec(50_000, 50_000, -10, 10, false, 42L);
        assertEquals(2_500_000_000L, large.elementCount());

        assertThrows(IllegalArgumentException.class, () -> new MatrixGenerationSpec(0, 10, 0, 10, false, 1L));
        assertThrows(IllegalArgumentException.class, () -> new MatrixGenerationSpec(10, -1, 0, 10, false, 1L));
        assertThrows(IllegalArgumentException.class, () -> new MatrixGenerationSpec(10, 10, 5, 1, true, 1L));
        assertThrows(IllegalArgumentException.class, () -> new MatrixGenerationSpec(10, 10, 0.2, 0.8, false, 1L));
        assertThrows(IllegalArgumentException.class, () -> new MatrixGenerationSpec(10, 10, Double.NaN, 1.0, true, 1L));
    }
}
