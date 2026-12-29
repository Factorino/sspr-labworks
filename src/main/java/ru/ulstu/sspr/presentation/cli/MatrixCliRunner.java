package ru.ulstu.sspr.presentation.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.interactor.SubmitMatrixInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Incoming CLI adapter: reads or resolves input matrices, submits them through
 * the submit interactor, and prints formatted output to the console.
 */
public final class MatrixCliRunner {
    private static final String WHITESPACE_REGEX = "\\s+";
    private static final String VALUE_DELIMITER_REGEX = "[,\\s]+";
    private static final int MIN_INTERACTIVE_ROWS = 2;
    private static final int MIN_INTERACTIVE_COLS = 1;

    private static final String ERR_NULL_INTERACTOR = "submitInteractor must not be null";
    private static final String ERR_NULL_CODEC = "codec must not be null";
    private static final String ERR_NULL_IN = "in must not be null";
    private static final String ERR_NULL_OUT = "out must not be null";

    private static final String LOG_INPUT_MATRIX_FORMAT = "[Client] Input matrix (%dx%d):%n%s%n";
    private static final String LOG_SENDING = "[Client] Sending matrix to ComputeService...";
    private static final String LOG_RECEIVED_RESULT_FORMAT = "[Client] Received result from ComputeService: %s%n";

    private static final String PROMPT_SIZE = "[Client] Enter matrix size N (for NxN) or '<rows> <cols>': ";
    private static final String PROMPT_ROW_FORMAT = "[Client] Row %d (%d numbers separated by space): ";

    private static final String ERR_EMPTY_SIZE = "Empty size input";
    private static final String ERR_MIN_DIMENSIONS = "Matrix must have at least 2 rows and 1 column";
    private static final String ERR_UNEXPECTED_EOF_FORMAT = "Unexpected end of input at row %d";
    private static final String ERR_ROW_LENGTH_FORMAT = "Expected %d numbers in row %d";

    private final SubmitMatrixInteractor submitInteractor;
    private final MatrixCodecPort codec;
    private final InputStream in;
    private final PrintStream out;

    public MatrixCliRunner(SubmitMatrixInteractor submitInteractor, MatrixCodecPort codec, PrintStream out) {
        this(submitInteractor, codec, System.in, out);
    }

    public MatrixCliRunner(
            SubmitMatrixInteractor submitInteractor,
            MatrixCodecPort codec,
            InputStream in,
            PrintStream out
    ) {
        this.submitInteractor = Objects.requireNonNull(submitInteractor, ERR_NULL_INTERACTOR);
        this.codec = Objects.requireNonNull(codec, ERR_NULL_CODEC);
        this.in = Objects.requireNonNull(in, ERR_NULL_IN);
        this.out = Objects.requireNonNull(out, ERR_NULL_OUT);
    }

    public ComputeResponse submitAndDisplay(Matrix matrix) {
        out.printf(LOG_INPUT_MATRIX_FORMAT, matrix.rows(), matrix.cols(), MatrixTextFormatter.formatMatrix(matrix));
        out.println(LOG_SENDING);

        ComputeResponse response = submitInteractor.execute(matrix);
        out.printf(LOG_RECEIVED_RESULT_FORMAT, MatrixTextFormatter.formatSummary(response));
        return response;
    }

    public Matrix resolveMatrix(
            boolean interactive,
            String inlineMatrix,
            int size,
            double min,
            double max,
            boolean fractional,
            long seed
    ) throws IOException {
        if (interactive) {
            return readMatrixInteractively();
        }
        if (inlineMatrix != null) {
            return codec.parseInlineMatrix(inlineMatrix);
        }
        return Matrix.random(size, size, min, max, fractional, seed);
    }

    public Matrix readMatrixInteractively() throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));

        out.print(PROMPT_SIZE);
        out.flush();
        String sizeLine = reader.readLine();
        if (sizeLine == null || sizeLine.isBlank()) {
            throw new IllegalArgumentException(ERR_EMPTY_SIZE);
        }

        String[] dims = sizeLine.trim().split(WHITESPACE_REGEX);
        int rows = Integer.parseInt(dims[0]);
        int cols = dims.length > 1 ? Integer.parseInt(dims[1]) : rows;
        if (rows < MIN_INTERACTIVE_ROWS || cols < MIN_INTERACTIVE_COLS) {
            throw new IllegalArgumentException(ERR_MIN_DIMENSIONS);
        }

        double[][] data = new double[rows][cols];
        for (int i = 0; i < rows; i++) {
            out.printf(PROMPT_ROW_FORMAT, i + 1, cols);
            out.flush();
            String rowLine = reader.readLine();
            if (rowLine == null) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_UNEXPECTED_EOF_FORMAT, i + 1));
            }
            String[] tokens = rowLine.trim().split(VALUE_DELIMITER_REGEX);
            if (tokens.length != cols) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_ROW_LENGTH_FORMAT, cols, i + 1));
            }
            for (int j = 0; j < cols; j++) {
                data[i][j] = Double.parseDouble(tokens[j]);
            }
        }

        return new Matrix(data);
    }
}
