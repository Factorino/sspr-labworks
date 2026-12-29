package ru.ulstu.sspr.presentation.common;

import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.SortMatrixResponse;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Human-readable text formatter for matrices, bounded previews, and timing summaries.
 */
public final class MatrixTextFormatter {
    private static final double POSITIVE_ZERO = 0.0;
    private static final long NANOS_PER_MICROSECOND = 1_000L;
    private static final long NANOS_PER_MILLISECOND = 1_000_000L;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private static final String INTEGER_NUMBER_FORMAT = "%.0f";
    private static final String FRACTIONAL_NUMBER_FORMAT = "%.2f";
    private static final String ROW_PREFIX = "  [";
    private static final String ROW_SUFFIX = "]";
    private static final String VALUE_SEPARATOR = ", ";
    private static final String ELLIPSIS = "...";
    private static final String OMITTED_ROWS_FORMAT = "  ... (%d more rows)";

    private static final String NANOS_FORMAT = "%d ns";
    private static final String MICROS_FORMAT = "%.2f us";
    private static final String MILLIS_FORMAT = "%.2f ms";
    private static final String SECONDS_FORMAT = "%.3f s";
    private static final String SORT_SUMMARY_FORMAT =
            "%s: sorted %dx%d matrix in %s";

    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NULL_RESPONSE = "response must not be null";
    private static final String ERR_NON_POSITIVE_LIMIT = "Preview limits must be positive";
    private static final String ERR_NEGATIVE_DURATION = "elapsedNanos must not be negative";

    private MatrixTextFormatter() {
    }

    public static String formatMatrix(Matrix matrix) {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        return formatPreview(matrix, matrix.rows(), matrix.cols());
    }

    public static String formatPreview(Matrix matrix, int maxRows, int maxCols) {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        if (maxRows <= 0 || maxCols <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_LIMIT);
        }

        int visibleRows = Math.min(matrix.rows(), maxRows);
        int visibleCols = Math.min(matrix.cols(), maxCols);
        boolean colsTruncated = visibleCols < matrix.cols();
        boolean rowsTruncated = visibleRows < matrix.rows();

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < visibleRows; i++) {
            sb.append(ROW_PREFIX);
            for (int j = 0; j < visibleCols; j++) {
                if (j > 0) {
                    sb.append(VALUE_SEPARATOR);
                }
                sb.append(formatElement(matrix, i, j));
            }
            if (colsTruncated) {
                sb.append(VALUE_SEPARATOR).append(ELLIPSIS);
            }
            sb.append(ROW_SUFFIX);
            if (i + 1 < visibleRows || rowsTruncated) {
                sb.append(System.lineSeparator());
            }
        }

        if (rowsTruncated) {
            sb.append(String.format(Locale.ROOT, OMITTED_ROWS_FORMAT, matrix.rows() - visibleRows));
        }

        return sb.toString();
    }

    public static String formatElement(Matrix matrix, int row, int col) {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        return formatNumber(matrix.get(row, col), matrix.isFractional());
    }

    public static String formatNumber(double value, boolean fractional) {
        double normalized = value + POSITIVE_ZERO;
        if (!fractional) {
            return String.format(Locale.ROOT, INTEGER_NUMBER_FORMAT, normalized);
        }
        return String.format(Locale.ROOT, FRACTIONAL_NUMBER_FORMAT, normalized);
    }

    public static String formatDuration(long elapsedNanos) {
        if (elapsedNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_DURATION);
        }
        if (elapsedNanos < NANOS_PER_MICROSECOND) {
            return String.format(Locale.ROOT, NANOS_FORMAT, elapsedNanos);
        }
        if (elapsedNanos < NANOS_PER_MILLISECOND) {
            return String.format(Locale.ROOT, MICROS_FORMAT, elapsedNanos / (double) NANOS_PER_MICROSECOND);
        }
        if (elapsedNanos < NANOS_PER_SECOND) {
            return String.format(Locale.ROOT, MILLIS_FORMAT, elapsedNanos / (double) NANOS_PER_MILLISECOND);
        }
        return String.format(Locale.ROOT, SECONDS_FORMAT, elapsedNanos / (double) NANOS_PER_SECOND);
    }

    public static String formatSortSummary(SortMatrixResponse response) {
        Objects.requireNonNull(response, ERR_NULL_RESPONSE);
        Matrix sorted = response.sortedMatrix();
        return String.format(
                Locale.ROOT,
                SORT_SUMMARY_FORMAT,
                response.algorithmName(),
                sorted.rows(),
                sorted.cols(),
                formatDuration(response.elapsedNanos())
        );
    }
}
