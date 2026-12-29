package ru.ulstu.sspr.presentation.common;

import java.util.Locale;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Human-readable text formatter for matrices and computation responses.
 */
public final class MatrixTextFormatter {
    private static final double INTEGRAL_FORMAT_THRESHOLD = 1e15;

    private static final String INTEGER_NUMBER_FORMAT = "%7.0f";
    private static final String FRACTIONAL_NUMBER_FORMAT = "%7.2f";
    private static final String ROW_PREFIX = "  [";
    private static final String ROW_SUFFIX = "]";
    private static final String VALUE_SEPARATOR = ", ";

    private static final String SUMMARY_FORMAT =
            "min = %s at position [%d][%d] (1-based: row %d, col %d; checked %d elements below main diagonal)";

    private MatrixTextFormatter() {
    }

    public static String formatMatrix(Matrix matrix) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < matrix.rows(); i++) {
            sb.append(ROW_PREFIX);
            for (int j = 0; j < matrix.cols(); j++) {
                if (j > 0) {
                    sb.append(VALUE_SEPARATOR);
                }
                sb.append(formatNumber(matrix.get(i, j)));
            }
            sb.append(ROW_SUFFIX);
            if (i + 1 < matrix.rows()) {
                sb.append(System.lineSeparator());
            }
        }
        return sb.toString();
    }

    public static String formatNumber(double value) {
        if (Double.compare(value, Math.rint(value)) == 0 && Math.abs(value) < INTEGRAL_FORMAT_THRESHOLD) {
            return String.format(Locale.ROOT, INTEGER_NUMBER_FORMAT, value);
        }
        return String.format(Locale.ROOT, FRACTIONAL_NUMBER_FORMAT, value);
    }

    public static String formatSummary(ComputeResponse response) {
        return String.format(
                Locale.ROOT,
                SUMMARY_FORMAT,
                formatNumber(response.value()).trim(),
                response.row(),
                response.column(),
                response.row() + 1,
                response.column() + 1,
                response.elementsChecked()
        );
    }
}
