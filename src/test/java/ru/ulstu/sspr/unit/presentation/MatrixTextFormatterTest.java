package ru.ulstu.sspr.unit.presentation;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.SortMatrixResponse;
import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixTextFormatterTest {
    @Test
    void formatsIntegerAndFractionalNumbersConsistently() {
        assertEquals("42", MatrixTextFormatter.formatNumber(42.0, false));
        assertEquals("0", MatrixTextFormatter.formatNumber(-0.0, false));
        assertEquals("3.00", MatrixTextFormatter.formatNumber(3.0, true));
        assertEquals("-12.75", MatrixTextFormatter.formatNumber(-12.75, true));
    }

    @Test
    void formatsBoundedPreviewForLargeMatrices() {
        Matrix matrix = new IntMatrix(new int[][]{
                {1, 2, 3, 4},
                {5, 6, 7, 8},
                {9, 10, 11, 12}
        });

        String preview = MatrixTextFormatter.formatPreview(matrix, 2, 2);

        assertTrue(preview.contains("[1, 2, ...]"));
        assertTrue(preview.contains("[5, 6, ...]"));
        assertTrue(preview.contains("(1 more rows)"));
    }

    @Test
    void formatsDurationsAndSortSummaryAcrossUnits() {
        assertEquals("450 ns", MatrixTextFormatter.formatDuration(450L));
        assertEquals("12.50 us", MatrixTextFormatter.formatDuration(12_500L));
        assertEquals("34.50 ms", MatrixTextFormatter.formatDuration(34_500_000L));
        assertEquals("2.500 s", MatrixTextFormatter.formatDuration(2_500_000_000L));

        Matrix sorted = new DoubleMatrix(new double[][]{{1.0, 2.0}, {3.0, 4.0}});
        SortMatrixResponse response = new SortMatrixResponse(sorted, "sequential", 15_000_000L);
        assertEquals("sequential: sorted 2x2 matrix in 15.00 ms", MatrixTextFormatter.formatSortSummary(response));

        assertThrows(IllegalArgumentException.class, () -> MatrixTextFormatter.formatDuration(-1L));
    }
}
