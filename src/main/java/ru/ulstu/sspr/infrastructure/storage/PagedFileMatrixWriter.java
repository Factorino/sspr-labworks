package ru.ulstu.sspr.infrastructure.storage;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.SplittableRandom;
import java.util.concurrent.CancellationException;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;
import ru.ulstu.sspr.domain.service.MatrixGenerator;

/**
 * Package-private sequential writer populating temporary binary backing files
 * for {@link PagedFileMatrix}.
 */
final class PagedFileMatrixWriter {
    static final int WRITE_CHUNK_ELEMENTS = 65_536;

    private static final String ERR_CANCELLED = "Matrix generation was cancelled";

    private final FileChannel channel;
    private final MatrixGenerationSpec spec;
    private final double[] firstColumn;
    private final GenerationProgressListener progressListener;
    private final SplittableRandom rng;

    PagedFileMatrixWriter(
            FileChannel channel,
            MatrixGenerationSpec spec,
            double[] firstColumn,
            GenerationProgressListener progressListener
    ) {
        this.channel = channel;
        this.spec = spec;
        this.firstColumn = firstColumn;
        this.progressListener = progressListener;
        this.rng = new SplittableRandom(spec.seed());
    }

    private static void checkNotInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException(ERR_CANCELLED);
        }
    }

    void writeAll(boolean intEncoded) throws IOException {
        if (intEncoded) {
            writeIntRows();
        } else {
            writeDoubleRows();
        }
    }

    private void writeIntRows() throws IOException {
        int rows = spec.rows();
        int chunkCapacity = Math.min(spec.cols(), WRITE_CHUNK_ELEMENTS);
        int[] intChunk = new int[chunkCapacity];
        ByteBuffer byteBuffer = ByteBuffer.allocate(chunkCapacity * Integer.BYTES);

        for (int row = 0; row < rows; row++) {
            checkNotInterrupted();
            writeIntRow(row, intChunk, byteBuffer);
            notifyProgress(row + 1, rows);
        }
    }

    private void writeDoubleRows() throws IOException {
        int rows = spec.rows();
        int chunkCapacity = Math.min(spec.cols(), WRITE_CHUNK_ELEMENTS);
        double[] doubleChunk = new double[chunkCapacity];
        ByteBuffer byteBuffer = ByteBuffer.allocate(chunkCapacity * Double.BYTES);

        for (int row = 0; row < rows; row++) {
            checkNotInterrupted();
            writeDoubleRow(row, doubleChunk, byteBuffer);
            notifyProgress(row + 1, rows);
        }
    }

    private void writeIntRow(int row, int[] intChunk, ByteBuffer byteBuffer) throws IOException {
        int cols = spec.cols();
        int writtenCols = 0;
        while (writtenCols < cols) {
            int sliceLen = Math.min(intChunk.length, cols - writtenCols);
            MatrixGenerator.fillIntSlice(rng, intChunk, sliceLen, spec);
            if (writtenCols == 0) {
                firstColumn[row] = intChunk[0];
            }

            byteBuffer.clear();
            byteBuffer.asIntBuffer().put(intChunk, 0, sliceLen);
            byteBuffer.limit(sliceLen * Integer.BYTES);
            writeFully(byteBuffer);

            writtenCols += sliceLen;
        }
    }

    private void writeDoubleRow(int row, double[] doubleChunk, ByteBuffer byteBuffer) throws IOException {
        int cols = spec.cols();
        int writtenCols = 0;
        while (writtenCols < cols) {
            int sliceLen = Math.min(doubleChunk.length, cols - writtenCols);
            if (spec.fractional()) {
                MatrixGenerator.fillFractionalSlice(rng, doubleChunk, sliceLen, spec);
            } else {
                MatrixGenerator.fillWideIntegralSlice(rng, doubleChunk, sliceLen, spec);
            }
            if (writtenCols == 0) {
                firstColumn[row] = doubleChunk[0];
            }

            byteBuffer.clear();
            byteBuffer.asDoubleBuffer().put(doubleChunk, 0, sliceLen);
            byteBuffer.limit(sliceLen * Double.BYTES);
            writeFully(byteBuffer);

            writtenCols += sliceLen;
        }
    }

    private void writeFully(ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) {
            channel.write(buffer);
        }
    }

    private void notifyProgress(int completedRows, int totalRows) {
        if (progressListener != null) {
            progressListener.onProgress(completedRows, totalRows);
        }
    }
}
