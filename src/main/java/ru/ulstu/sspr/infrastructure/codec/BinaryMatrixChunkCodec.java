package ru.ulstu.sspr.infrastructure.codec;

import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.port.ChunkCodecPort;

/**
 * Compact binary {@link ChunkCodecPort} encoding rectangular {@code double[][]} chunks
 * as {@code [int rows][int cols][double... row-major]} for low-overhead HTTP transfer.
 */
public final class BinaryMatrixChunkCodec implements ChunkCodecPort {
    private static final int HEADER_BYTES = Integer.BYTES * 2;

    private static final String ERR_NULL_ROWS = "rows must not be null";
    private static final String ERR_EMPTY_CHUNK = "Chunk must contain at least one row and column";
    private static final String ERR_NULL_PAYLOAD = "payload must not be null";
    private static final String ERR_INVALID_HEADER = "Binary chunk payload is shorter than header";
    private static final String ERR_INVALID_DIMENSIONS_FORMAT = "Invalid chunk dimensions: %dx%d";
    private static final String ERR_INVALID_LENGTH_FORMAT =
            "Binary chunk length (%d bytes) does not match expected %d bytes";

    @Override
    public byte[] encode(double[][] rows, int cols) {
        Objects.requireNonNull(rows, ERR_NULL_ROWS);
        if (rows.length == 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_EMPTY_CHUNK);
        }

        int totalBytes = HEADER_BYTES + rows.length * cols * Double.BYTES;
        ByteBuffer buffer = ByteBuffer.allocate(totalBytes);
        buffer.putInt(rows.length);
        buffer.putInt(cols);

        for (double[] row : rows) {
            for (int c = 0; c < cols; c++) {
                buffer.putDouble(row[c]);
            }
        }
        return buffer.array();
    }

    @Override
    public double[][] decode(byte[] payload) {
        Objects.requireNonNull(payload, ERR_NULL_PAYLOAD);
        if (payload.length < HEADER_BYTES) {
            throw new IllegalArgumentException(ERR_INVALID_HEADER);
        }

        ByteBuffer buffer = ByteBuffer.wrap(payload);
        int rows = buffer.getInt();
        int cols = buffer.getInt();
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_DIMENSIONS_FORMAT, rows, cols)
            );
        }

        long expectedBytes = HEADER_BYTES + ((long) rows * cols * Double.BYTES);
        if (payload.length != expectedBytes) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_LENGTH_FORMAT, payload.length, expectedBytes)
            );
        }

        double[][] result = new double[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                result[r][c] = buffer.getDouble();
            }
        }
        return result;
    }
}
