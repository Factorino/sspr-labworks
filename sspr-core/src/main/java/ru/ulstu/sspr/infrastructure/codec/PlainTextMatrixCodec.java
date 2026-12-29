package ru.ulstu.sspr.infrastructure.codec;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;

/**
 * Plain-text codec for transmitting matrices and computation results between client and server.
 */
public final class PlainTextMatrixCodec implements MatrixCodecPort {
    private static final String LINE_BREAK_REGEX = "\\R";
    private static final String WHITESPACE_REGEX = "\\s+";
    private static final String INLINE_ROW_DELIMITER = ";";
    private static final String INLINE_VALUE_DELIMITER_REGEX = "[,\\s]+";

    private static final char SPACE = ' ';
    private static final char NEWLINE = '\n';
    private static final char KEY_VALUE_SEPARATOR = '=';
    private static final int HEADER_TOKEN_COUNT = 2;

    private static final String FIELD_VALUE = "VALUE";
    private static final String FIELD_ROW = "ROW";
    private static final String FIELD_COL = "COL";
    private static final String FIELD_CHECKED = "CHECKED";

    private static final String DOUBLE_FORMAT = "%s";
    private static final String RESPONSE_FORMAT =
            FIELD_VALUE + "=%s\n"
                    + FIELD_ROW + "=%d\n"
                    + FIELD_COL + "=%d\n"
                    + FIELD_CHECKED + "=%d\n";

    private static final String ERR_NULL_MATRIX = "Matrix must not be null";
    private static final String ERR_NULL_RESPONSE = "ComputeResponse must not be null";
    private static final String ERR_EMPTY_MATRIX_PAYLOAD = "Matrix payload is empty";
    private static final String ERR_EMPTY_INLINE_SPEC = "Inline matrix specification is empty";
    private static final String ERR_EMPTY_RESULT_PAYLOAD = "Result payload is empty";
    private static final String ERR_INVALID_HEADER_FORMAT = "Expected header '<rows> <cols>', got: %s";
    private static final String ERR_NON_POSITIVE_DIMENSIONS = "Matrix dimensions must be positive";
    private static final String ERR_ROW_COUNT_MISMATCH_FORMAT = "Expected %d matrix rows, got %d";
    private static final String ERR_COL_COUNT_MISMATCH_FORMAT = "Row %d expected %d values, got %d";
    private static final String ERR_EMPTY_INLINE_ROW_FORMAT = "Empty row at index %d";
    private static final String ERR_INCOMPLETE_RESULT_FORMAT = "Incomplete result payload: %s";

    @Override
    public String encodeMatrix(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(matrix.rows()).append(SPACE).append(matrix.cols()).append(NEWLINE);

        for (int i = 0; i < matrix.rows(); i++) {
            for (int j = 0; j < matrix.cols(); j++) {
                if (j > 0) {
                    sb.append(SPACE);
                }
                sb.append(String.format(Locale.ROOT, DOUBLE_FORMAT, matrix.get(i, j)));
            }
            sb.append(NEWLINE);
        }

        return sb.toString();
    }

    @Override
    public Matrix decodeMatrix(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException(ERR_EMPTY_MATRIX_PAYLOAD);
        }

        String[] lines = payload.trim().split(LINE_BREAK_REGEX);
        String[] header = lines[0].trim().split(WHITESPACE_REGEX);
        if (header.length != HEADER_TOKEN_COUNT) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_INVALID_HEADER_FORMAT, lines[0]));
        }

        int rows = Integer.parseInt(header[0]);
        int cols = Integer.parseInt(header[1]);
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_DIMENSIONS);
        }
        if (lines.length - 1 != rows) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_ROW_COUNT_MISMATCH_FORMAT, rows, lines.length - 1)
            );
        }

        double[][] data = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            String[] tokens = lines[i + 1].trim().split(WHITESPACE_REGEX);
            if (tokens.length != cols) {
                throw new IllegalArgumentException(
                        String.format(Locale.ROOT, ERR_COL_COUNT_MISMATCH_FORMAT, i, cols, tokens.length)
                );
            }
            for (int j = 0; j < cols; j++) {
                data[i][j] = Double.parseDouble(tokens[j]);
            }
        }

        return new Matrix(data);
    }

    /**
     * Parses compact CLI matrix string like "1,2,3;4,5,6;7,8,9".
     */
    @Override
    public Matrix parseInlineMatrix(String spec) {
        if (spec == null || spec.isBlank()) {
            throw new IllegalArgumentException(ERR_EMPTY_INLINE_SPEC);
        }

        String[] rowStrings = spec.trim().split(INLINE_ROW_DELIMITER);
        double[][] data = new double[rowStrings.length][];
        for (int i = 0; i < rowStrings.length; i++) {
            String[] colStrings = rowStrings[i].trim().split(INLINE_VALUE_DELIMITER_REGEX);
            if (colStrings.length == 0 || colStrings[0].isEmpty()) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_EMPTY_INLINE_ROW_FORMAT, i));
            }
            data[i] = new double[colStrings.length];
            for (int j = 0; j < colStrings.length; j++) {
                data[i][j] = Double.parseDouble(colStrings[j]);
            }
        }

        return new Matrix(data);
    }

    @Override
    public String encodeResponse(ComputeResponse response) {
        if (response == null) {
            throw new IllegalArgumentException(ERR_NULL_RESPONSE);
        }

        return String.format(
                Locale.ROOT,
                RESPONSE_FORMAT,
                response.value(),
                response.row(),
                response.column(),
                response.elementsChecked()
        );
    }

    @Override
    public ComputeResponse decodeResponse(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException(ERR_EMPTY_RESULT_PAYLOAD);
        }

        Map<String, String> fields = new HashMap<>();
        for (String line : payload.trim().split(LINE_BREAK_REGEX)) {
            int eq = line.indexOf(KEY_VALUE_SEPARATOR);
            if (eq > 0) {
                fields.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }

        if (!fields.containsKey(FIELD_VALUE) || !fields.containsKey(FIELD_ROW)
                || !fields.containsKey(FIELD_COL) || !fields.containsKey(FIELD_CHECKED)) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_INCOMPLETE_RESULT_FORMAT, payload));
        }

        MinBelowDiagonalResult result = new MinBelowDiagonalResult(
                Double.parseDouble(fields.get(FIELD_VALUE)),
                Integer.parseInt(fields.get(FIELD_ROW)),
                Integer.parseInt(fields.get(FIELD_COL)),
                Integer.parseInt(fields.get(FIELD_CHECKED))
        );
        return ComputeResponse.from(result);
    }
}
