package ru.ulstu.sspr.unit.domain;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixGeneratorTest {
    private static final double EPSILON = 1e-9;

    private final MatrixGenerator generator = new MatrixGenerator();

    @Test
    void generatesDeterministicCompactIntegerMatrixWithinRange() {
        MatrixGenerationSpec spec = new MatrixGenerationSpec(20, 15, -50, 50, false, 2026L);

        Matrix first = generator.generate(spec);
        Matrix second = generator.generate(spec);

        assertInstanceOf(IntMatrix.class, first);
        assertFalse(first.isFractional());
        assertEquals(first, second);

        for (int i = 0; i < first.rows(); i++) {
            for (int j = 0; j < first.cols(); j++) {
                double value = first.get(i, j);
                assertTrue(value >= -50.0 && value <= 50.0);
                assertEquals(Math.rint(value), value, EPSILON);
            }
        }
    }

    @Test
    void generatesFractionalMatrixWithinNormalAndTinyRanges() {
        MatrixGenerationSpec normalSpec = new MatrixGenerationSpec(12, 10, -25.5, 25.5, true, 77L);
        Matrix normal = generator.generate(normalSpec);

        assertInstanceOf(DoubleMatrix.class, normal);
        assertTrue(normal.isFractional());
        for (int i = 0; i < normal.rows(); i++) {
            for (int j = 0; j < normal.cols(); j++) {
                double value = normal.get(i, j);
                assertTrue(value >= -25.5 && value <= 25.5);
            }
        }

        MatrixGenerationSpec tinySpec = new MatrixGenerationSpec(8, 8, 0.001, 0.005, true, 88L);
        Matrix tiny = generator.generate(tinySpec);
        for (int i = 0; i < tiny.rows(); i++) {
            for (int j = 0; j < tiny.cols(); j++) {
                double value = tiny.get(i, j);
                assertTrue(value >= 0.001 && value <= 0.005);
            }
        }
    }

    @Test
    void reportsRowByRowProgressAndHandlesLargeMatrixAbove1000x1000() {
        MatrixGenerationSpec largeSpec = MatrixGenerationSpec.square(1_050, -1_000, 1_000, false, 20L);
        AtomicInteger callbackCount = new AtomicInteger();
        AtomicInteger lastCompleted = new AtomicInteger();

        Matrix matrix = generator.generate(largeSpec, (completed, total) -> {
            callbackCount.incrementAndGet();
            lastCompleted.set(completed);
            assertEquals(1_050, total);
        });

        assertEquals(1_050, matrix.rows());
        assertEquals(1_050, matrix.cols());
        assertEquals(1_050, callbackCount.get());
        assertEquals(1_050, lastCompleted.get());
    }

    @Test
    void fallsBackToDoubleMatrixForIntegralRangesExceedingIntLimits() {
        MatrixGenerationSpec wideSpec = new MatrixGenerationSpec(4, 4, 3_000_000_000.0, 3_000_000_100.0, false, 9L);

        Matrix matrix = generator.generate(wideSpec);

        assertInstanceOf(DoubleMatrix.class, matrix);
        assertFalse(matrix.isFractional());
        for (int i = 0; i < matrix.rows(); i++) {
            for (int j = 0; j < matrix.cols(); j++) {
                double value = matrix.get(i, j);
                assertTrue(value >= 3_000_000_000.0 && value <= 3_000_000_100.0);
                assertEquals(Math.rint(value), value, EPSILON);
            }
        }
    }
}
