package ru.ulstu.sspr.infrastructure.storage;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CancellationException;

import ru.ulstu.sspr.application.port.MatrixTextFilePort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;

/**
 * Streaming plain-text matrix exporter writing one row per line in UTF-8
 * without materializing the entire matrix text in heap memory.
 */
public final class TextFileMatrixStorage implements MatrixTextFilePort {
    private static final int WRITER_BUFFER_CHARS = 262_144;
    private static final int ESTIMATED_CHARS_PER_CELL = 8;
    private static final char VALUE_SEPARATOR = ' ';
    private static final char LINE_SEPARATOR = '\n';
    private static final double POSITIVE_ZERO = 0.0;

    private static final String INTEGER_FORMAT = "%.0f";
    private static final String FRACTIONAL_FORMAT = "%.2f";
    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NULL_TARGET = "targetFile must not be null";
    private static final String ERR_CANCELLED = "Matrix file export was cancelled";

    private static void checkNotInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException(ERR_CANCELLED);
        }
    }

    private static String formatValue(double value, boolean fractional) {
        double normalized = value + POSITIVE_ZERO;
        if (!fractional) {
            return String.format(Locale.ROOT, INTEGER_FORMAT, normalized);
        }
        return String.format(Locale.ROOT, FRACTIONAL_FORMAT, normalized);
    }

    private static void writeRow(
            BufferedWriter writer,
            StringBuilder lineBuilder,
            double[] rowValues,
            boolean fractional
    ) throws IOException {
        lineBuilder.setLength(0);
        for (int c = 0; c < rowValues.length; c++) {
            if (c > 0) {
                lineBuilder.append(VALUE_SEPARATOR);
            }
            lineBuilder.append(formatValue(rowValues[c], fractional));
        }
        lineBuilder.append(LINE_SEPARATOR);
        writer.write(lineBuilder.toString());
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Best-effort cleanup of partially written export file.
        }
    }

    @Override
    public long saveToTextFile(
            Matrix matrix,
            Path targetFile,
            GenerationProgressListener progressListener
    ) {
        Objects.requireNonNull(matrix, ERR_NULL_MATRIX);
        Objects.requireNonNull(targetFile, ERR_NULL_TARGET);

        int rows = matrix.rows();
        int cols = matrix.cols();
        boolean fractional = matrix.isFractional();
        StringBuilder lineBuilder = new StringBuilder(Math.min(cols * ESTIMATED_CHARS_PER_CELL, WRITER_BUFFER_CHARS));

        try {
            Path parent = targetFile.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            try (BufferedWriter writer = new BufferedWriter(
                    Files.newBufferedWriter(targetFile, StandardCharsets.UTF_8),
                    WRITER_BUFFER_CHARS
            )) {
                for (int r = 0; r < rows; r++) {
                    checkNotInterrupted();
                    writeRow(writer, lineBuilder, matrix.copyRow(r), fractional);
                    if (progressListener != null) {
                        progressListener.onProgress(r + 1, rows);
                    }
                }
            }

            return Files.size(targetFile);
        } catch (CancellationException e) {
            deleteQuietly(targetFile);
            throw e;
        } catch (IOException e) {
            deleteQuietly(targetFile);
            throw new UncheckedIOException(e);
        }
    }
}
