package ru.ulstu.sspr.unit.domain;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;
import ru.ulstu.sspr.domain.service.MatrixDiagonalService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatrixDiagonalServiceTest {
    private static final double EPSILON = 1e-9;

    private final MatrixDiagonalService service = new MatrixDiagonalService();

    @Test
    void findsMinimumBelowMainDiagonalIgnoringDiagonalAndUpperTriangle() {
        Matrix matrix = new Matrix(new double[][]{
                {-999, -500, -300},
                {  12, -888, -200},
                {  -4,    7, -777}
        });

        MinBelowDiagonalResult result = service.findMinBelowMainDiagonal(matrix);

        assertEquals(-4.0, result.value(), EPSILON);
        assertEquals(2, result.row());
        assertEquals(0, result.column());
        assertEquals(3, result.elementsChecked());
    }

    @Test
    void handlesFractionalValuesInFourByFourMatrix() {
        Matrix matrix = new Matrix(new double[][]{
                { 1.1,  2.2,  3.3,  4.4},
                { 5.5,  0.1,  6.6,  7.7},
                { 2.5, -1.75, 0.2,  8.8},
                { 9.9,  0.5, -1.76, 0.3}
        });

        MinBelowDiagonalResult result = service.findMinBelowMainDiagonal(matrix);

        assertEquals(-1.76, result.value(), EPSILON);
        assertEquals(3, result.row());
        assertEquals(2, result.column());
        assertEquals(6, result.elementsChecked());
    }

    @Test
    void handlesDuplicateMinimumDeterministically() {
        Matrix matrix = new Matrix(new double[][]{
                {10, 20, 30},
                { 3, 40, 50},
                { 8,  3, 60}
        });

        MinBelowDiagonalResult result = service.findMinBelowMainDiagonal(matrix);

        assertEquals(3.0, result.value(), EPSILON);
        assertEquals(1, result.row());
        assertEquals(0, result.column());
    }

    @Test
    void handlesRectangularMatrices() {
        Matrix tall = new Matrix(new double[][]{
                { 1,  2},
                { 9,  4},
                {-7,  5},
                { 6, -12}
        });
        MinBelowDiagonalResult tallResult = service.findMinBelowMainDiagonal(tall);
        assertEquals(-12.0, tallResult.value(), EPSILON);
        assertEquals(3, tallResult.row());
        assertEquals(1, tallResult.column());
        assertEquals(5, tallResult.elementsChecked());

        Matrix wide = new Matrix(new double[][]{
                {-100, -200, -300, -400},
                {  42, -500, -600, -700}
        });
        MinBelowDiagonalResult wideResult = service.findMinBelowMainDiagonal(wide);
        assertEquals(42.0, wideResult.value(), EPSILON);
        assertEquals(1, wideResult.row());
        assertEquals(0, wideResult.column());
        assertEquals(1, wideResult.elementsChecked());
    }

    @Test
    void rejectsMatrixWithoutElementsBelowMainDiagonal() {
        Matrix single = new Matrix(new double[][]{{5.0}});
        Matrix oneRow = new Matrix(new double[][]{{1.0, 2.0, 3.0}});

        assertThrows(IllegalArgumentException.class, () -> service.findMinBelowMainDiagonal(single));
        assertThrows(IllegalArgumentException.class, () -> service.findMinBelowMainDiagonal(oneRow));
    }

    @Test
    void rejectsRaggedOrEmptyMatrix() {
        assertThrows(IllegalArgumentException.class, () -> new Matrix(new double[][]{}));
        assertThrows(IllegalArgumentException.class, () -> new Matrix(new double[][]{{1.0, 2.0}, {3.0}}));
    }
}
