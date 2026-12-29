package ru.ulstu.sspr.infrastructure.storage;

import java.io.Closeable;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.model.ReorderedMatrix;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;
import ru.ulstu.sspr.domain.service.MatrixGenerator;

/**
 * Scalable disk-backed {@link Matrix} storing rows in a temporary binary file with
 * a bounded LRU tile cache and in-memory first-column cache for fast Variant 20 sorting.
 */
public final class PagedFileMatrix implements Matrix, Closeable {
    private static final int TILE_ELEMENTS = 1_024;
    private static final int MAX_CACHED_TILES = 512;
    private static final float CACHE_LOAD_FACTOR = 0.75f;
    private static final int ROW_KEY_SHIFT = 32;
    private static final long UNSIGNED_INT_MASK = 0xFFFF_FFFFL;

    private static final String TEMP_FILE_PREFIX = "sspr-matrix-";
    private static final String TEMP_FILE_SUFFIX = ".bin";

    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_CLOSED = "PagedFileMatrix has already been closed";
    private static final String ERR_UNEXPECTED_EOF = "Unexpected end of matrix backing file";
    private static final String ERR_ROW_OUT_OF_BOUNDS_FORMAT =
            "Row index %d is out of bounds for %d rows";
    private static final String ERR_CELL_OUT_OF_BOUNDS_FORMAT =
            "Index [%d][%d] is out of bounds for %dx%d matrix";

    private final BackingFileLayout layout;
    private final int bytesPerElement;
    private final double[] firstColumn;
    private final Object cacheLock = new Object();
    private final Map<Long, double[]> tileCache;
    private volatile boolean closed;

    private PagedFileMatrix(BackingFileLayout layout, double[] firstColumn) {
        this.layout = layout;
        this.bytesPerElement = layout.intEncoded() ? Integer.BYTES : Double.BYTES;
        this.firstColumn = firstColumn;
        this.tileCache = createLruTileCache();
    }

    @Override
    public void close() throws IOException {
        synchronized (cacheLock) {
            if (closed) {
                return;
            }
            closed = true;
            tileCache.clear();
        }

        try {
            layout.channel().close();
        } finally {
            Files.deleteIfExists(layout.filePath());
        }
    }

    public static PagedFileMatrix generate(
            MatrixGenerationSpec spec,
            GenerationProgressListener progressListener
    ) {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);

        boolean useIntEncoding = MatrixGenerator.fitsInIntRange(spec);
        double[] firstCol = new double[spec.rows()];
        Path tempFile = null;
        FileChannel channel = null;

        try {
            tempFile = Files.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX);
            tempFile.toFile().deleteOnExit();
            channel = FileChannel.open(tempFile, StandardOpenOption.READ, StandardOpenOption.WRITE);

            PagedFileMatrixWriter writer = new PagedFileMatrixWriter(channel, spec, firstCol, progressListener);
            writer.writeAll(useIntEncoding);

            BackingFileLayout fileLayout = new BackingFileLayout(
                    tempFile,
                    channel,
                    spec.rows(),
                    spec.cols(),
                    spec.fractional(),
                    useIntEncoding
            );
            return new PagedFileMatrix(fileLayout, firstCol);
        } catch (IOException e) {
            closeAndDeleteQuietly(channel, tempFile);
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            closeAndDeleteQuietly(channel, tempFile);
            throw e;
        }
    }

    private static void readFully(FileChannel channel, ByteBuffer buffer, long startPosition) throws IOException {
        long position = startPosition;
        while (buffer.hasRemaining()) {
            int bytesRead = channel.read(buffer, position);
            if (bytesRead < 0) {
                throw new IOException(ERR_UNEXPECTED_EOF);
            }
            position += bytesRead;
        }
    }

    private static void transferAllBytes(FileChannel source, FileChannel target, long totalBytes) throws IOException {
        long transferred = 0L;
        while (transferred < totalBytes) {
            long step = source.transferTo(transferred, totalBytes - transferred, target);
            if (step <= 0L) {
                throw new IOException(ERR_UNEXPECTED_EOF);
            }
            transferred += step;
        }
    }

    private static Map<Long, double[]> createLruTileCache() {
        return new LinkedHashMap<>(MAX_CACHED_TILES + 1, CACHE_LOAD_FACTOR, true) {
            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, double[]> eldest) {
                return size() > MAX_CACHED_TILES;
            }
        };
    }

    private static void closeAndDeleteQuietly(FileChannel channel, Path tempFile) {
        if (channel != null) {
            try {
                channel.close();
            } catch (IOException ignored) {
                // Cleanup after generation failure or cancellation.
            }
        }
        if (tempFile != null) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
                // Best-effort temporary file cleanup.
            }
        }
    }

    @Override
    public int rows() {
        return layout.rows();
    }

    @Override
    public int cols() {
        return layout.cols();
    }

    @Override
    public boolean isFractional() {
        return layout.fractional();
    }

    @Override
    public double get(int row, int col) {
        requireOpen();
        requireValidCell(row, col);
        if (col == 0) {
            return firstColumn[row];
        }

        int tileIndex = col / TILE_ELEMENTS;
        int offsetInTile = col % TILE_ELEMENTS;
        long tileKey = (((long) row) << ROW_KEY_SHIFT) | (tileIndex & UNSIGNED_INT_MASK);

        synchronized (cacheLock) {
            requireOpen();
            double[] tile = tileCache.get(tileKey);
            if (tile == null) {
                tile = loadTile(row, tileIndex);
                tileCache.put(tileKey, tile);
            }
            return tile[offsetInTile];
        }
    }

    @Override
    public double firstElement(int row) {
        requireOpen();
        requireValidRow(row);
        return firstColumn[row];
    }

    @Override
    public double[] firstColumn() {
        requireOpen();
        return Arrays.copyOf(firstColumn, firstColumn.length);
    }

    @Override
    public double[] copyRow(int row) {
        requireOpen();
        requireValidRow(row);

        int cols = layout.cols();
        double[] result = new double[cols];
        int chunkLen = Math.min(cols, PagedFileMatrixWriter.WRITE_CHUNK_ELEMENTS);
        ByteBuffer buffer = ByteBuffer.allocate(chunkLen * bytesPerElement);
        int readCols = 0;

        try {
            while (readCols < cols) {
                int sliceLen = Math.min(chunkLen, cols - readCols);
                long byteOffset = (((long) row) * cols + readCols) * bytesPerElement;
                buffer.clear();
                buffer.limit(sliceLen * bytesPerElement);
                readFully(layout.channel(), buffer, byteOffset);
                buffer.flip();
                unpackBuffer(buffer, result, readCols, sliceLen);
                readCols += sliceLen;
            }
            return result;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public PagedFileMatrix copy() {
        requireOpen();

        Path copyPath = null;
        FileChannel copyChannel = null;
        try {
            copyPath = Files.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX);
            copyPath.toFile().deleteOnExit();
            copyChannel = FileChannel.open(copyPath, StandardOpenOption.READ, StandardOpenOption.WRITE);

            transferAllBytes(layout.channel(), copyChannel, elementCount() * bytesPerElement);

            BackingFileLayout copyLayout = new BackingFileLayout(
                    copyPath,
                    copyChannel,
                    layout.rows(),
                    layout.cols(),
                    layout.fractional(),
                    layout.intEncoded()
            );
            return new PagedFileMatrix(copyLayout, Arrays.copyOf(firstColumn, firstColumn.length));
        } catch (IOException e) {
            closeAndDeleteQuietly(copyChannel, copyPath);
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Matrix reorderRows(int[] rowOrder) {
        requireOpen();
        return ReorderedMatrix.of(this, rowOrder);
    }

    public Path backingFilePath() {
        return layout.filePath();
    }

    private double[] loadTile(int row, int tileIndex) {
        int cols = layout.cols();
        int startCol = tileIndex * TILE_ELEMENTS;
        int tileLen = Math.min(TILE_ELEMENTS, cols - startCol);
        long byteOffset = (((long) row) * cols + startCol) * bytesPerElement;
        ByteBuffer buffer = ByteBuffer.allocate(tileLen * bytesPerElement);

        try {
            readFully(layout.channel(), buffer, byteOffset);
            buffer.flip();
            double[] tile = new double[tileLen];
            unpackBuffer(buffer, tile, 0, tileLen);
            return tile;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void unpackBuffer(ByteBuffer buffer, double[] target, int offset, int length) {
        if (layout.intEncoded()) {
            for (int i = 0; i < length; i++) {
                target[offset + i] = buffer.getInt();
            }
            return;
        }

        for (int i = 0; i < length; i++) {
            target[offset + i] = buffer.getDouble();
        }
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException(ERR_CLOSED);
        }
    }

    private void requireValidRow(int row) {
        int rows = layout.rows();
        if (row < 0 || row >= rows) {
            throw new IndexOutOfBoundsException(
                    String.format(Locale.ROOT, ERR_ROW_OUT_OF_BOUNDS_FORMAT, row, rows)
            );
        }
    }

    private void requireValidCell(int row, int col) {
        int rows = layout.rows();
        int cols = layout.cols();
        if (row < 0 || row >= rows || col < 0 || col >= cols) {
            throw new IndexOutOfBoundsException(
                    String.format(Locale.ROOT, ERR_CELL_OUT_OF_BOUNDS_FORMAT, row, col, rows, cols)
            );
        }
    }

    private record BackingFileLayout(
            Path filePath,
            FileChannel channel,
            int rows,
            int cols,
            boolean fractional,
            boolean intEncoded
    ) {
    }
}
