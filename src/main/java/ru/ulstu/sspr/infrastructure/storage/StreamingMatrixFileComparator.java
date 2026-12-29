package ru.ulstu.sspr.infrastructure.storage;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;

import ru.ulstu.sspr.application.dto.CompareFilesRequest;
import ru.ulstu.sspr.application.dto.CompareFilesResponse;
import ru.ulstu.sspr.application.dto.ComparePhase;
import ru.ulstu.sspr.application.dto.CompareProgress;
import ru.ulstu.sspr.application.dto.RowMatch;
import ru.ulstu.sspr.application.port.CompareProgressListener;
import ru.ulstu.sspr.application.port.MatrixFileComparePort;
import ru.ulstu.sspr.application.port.RowMatchListener;

/**
 * Streaming two-pass comparator for large matrix text files.
 * Pass 1 indexes rows of the first file by 128-bit SHA-256 fingerprint and byte offset;
 * Pass 2 streams the second file, verifies candidate rows byte-for-byte, and notifies
 * {@link RowMatchListener} immediately upon each discovered match.
 */
public final class StreamingMatrixFileComparator implements MatrixFileComparePort {
    private static final int STREAM_BUFFER_BYTES = 262_144;
    private static final int INITIAL_LINE_BUFFER_BYTES = 4_096;
    private static final int BYTE_LF = '\n';
    private static final int BYTE_CR = '\r';

    private static final String ERR_NULL_REQUEST = "request must not be null";
    private static final String ERR_FILE_NOT_FOUND_PREFIX = "Файл не найден: ";

    private static void requireReadableFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException(ERR_FILE_NOT_FOUND_PREFIX + file);
        }
    }

    @Override
    public CompareFilesResponse compareRowByRow(
            CompareFilesRequest request,
            RowMatchListener matchListener,
            CompareProgressListener progressListener
    ) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);
        requireReadableFile(request.firstFile());
        requireReadableFile(request.secondFile());

        try {
            ComparisonSession session = new ComparisonSession(request, matchListener, progressListener);
            return session.execute();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record RowFingerprint(long highHash, long lowHash, int length) {
    }

    private record IndexedRow(int rowNumber, long byteOffset, int byteLength) {
    }

    private record FirstFileIndex(Map<RowFingerprint, List<IndexedRow>> byFingerprint, int rowCount) {
    }

    private static final class ComparisonSession {
        private static final int HALF_PERCENT = 50;
        private static final int MAX_PERCENT = 100;
        private static final long HALF_SCALE = 50L;
        private static final String HASH_ALGORITHM = "SHA-256";
        private static final String ERR_CANCELLED = "Matrix file comparison was cancelled";
        private static final String ERR_DIGEST_UNAVAILABLE = "SHA-256 digest algorithm unavailable";

        private final Path firstFile;
        private final Path secondFile;
        private final RowMatchListener matchListener;
        private final CompareProgressListener progressListener;

        private ComparisonSession(
                CompareFilesRequest request,
                RowMatchListener matchListener,
                CompareProgressListener progressListener
        ) {
            this.firstFile = request.firstFile();
            this.secondFile = request.secondFile();
            this.matchListener = matchListener;
            this.progressListener = progressListener;
        }

        private static void checkNotInterrupted() {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException(ERR_CANCELLED);
            }
        }

        private static MessageDigest createDigest() {
            try {
                return MessageDigest.getInstance(HASH_ALGORITHM);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(ERR_DIGEST_UNAVAILABLE, e);
            }
        }

        private static RowFingerprint computeFingerprint(MessageDigest digest, byte[] content, int length) {
            digest.reset();
            digest.update(content, 0, length);
            byte[] hash = digest.digest();
            long high = bytesToLong(hash, 0);
            long low = bytesToLong(hash, Long.BYTES);
            return new RowFingerprint(high, low, length);
        }

        private static long bytesToLong(byte[] bytes, int offset) {
            long value = 0L;
            for (int i = 0; i < Long.BYTES; i++) {
                value = (value << 8) | (bytes[offset + i] & 0xFFL);
            }
            return value;
        }

        private static int computePhasePercent(long processedBytes, long totalBytes, int basePercent) {
            if (totalBytes <= 0L) {
                return basePercent + HALF_PERCENT;
            }
            int phaseStep = (int) Math.min(HALF_PERCENT, (processedBytes * HALF_SCALE) / totalBytes);
            return Math.min(MAX_PERCENT, basePercent + phaseStep);
        }

        private static boolean exactBytesMatch(
                FileChannel firstChannel,
                IndexedRow candidate,
                byte[] secondRowBytes,
                int secondLength
        ) throws IOException {
            if (candidate.byteLength() != secondLength) {
                return false;
            }
            byte[] firstBytes = new byte[candidate.byteLength()];
            ByteBuffer buffer = ByteBuffer.wrap(firstBytes);
            long position = candidate.byteOffset();
            while (buffer.hasRemaining()) {
                int read = firstChannel.read(buffer, position);
                if (read < 0) {
                    return false;
                }
                position += read;
            }
            return Arrays.equals(firstBytes, 0, firstBytes.length, secondRowBytes, 0, secondLength);
        }

        private CompareFilesResponse execute() throws IOException {
            FirstFileIndex index = indexFirstFile();
            return compareSecondFile(index);
        }

        private FirstFileIndex indexFirstFile() throws IOException {
            MessageDigest digest = createDigest();
            long totalBytes = Files.size(firstFile);
            Map<RowFingerprint, List<IndexedRow>> byFingerprint = new HashMap<>();
            int rowNumber = 0;

            try (LineByteReader reader = new LineByteReader(firstFile)) {
                while (reader.nextLine()) {
                    checkNotInterrupted();
                    rowNumber++;

                    int contentLen = reader.trimmedLength();
                    RowFingerprint fingerprint = computeFingerprint(digest, reader.lineBytes(), contentLen);
                    IndexedRow entry = new IndexedRow(rowNumber, reader.lineStartOffset(), contentLen);
                    byFingerprint.computeIfAbsent(fingerprint, key -> new ArrayList<>(1)).add(entry);

                    notifyProgress(ComparePhase.INDEXING_FIRST, rowNumber, reader.bytesRead(), totalBytes, 0);
                }
            }

            return new FirstFileIndex(byFingerprint, rowNumber);
        }

        private CompareFilesResponse compareSecondFile(FirstFileIndex index) throws IOException {
            MessageDigest digest = createDigest();
            long totalBytes = Files.size(secondFile);
            int secondRowNumber = 0;
            long matches = 0L;

            try (FileChannel firstChannel = FileChannel.open(firstFile, StandardOpenOption.READ);
                 LineByteReader reader = new LineByteReader(secondFile)) {
                while (reader.nextLine()) {
                    checkNotInterrupted();
                    secondRowNumber++;

                    matches += emitMatchesForRow(firstChannel, index, reader, secondRowNumber, digest);
                    notifyProgress(
                            ComparePhase.COMPARING_SECOND,
                            secondRowNumber,
                            reader.bytesRead(),
                            totalBytes,
                            HALF_PERCENT
                    );
                }
            }

            return new CompareFilesResponse(index.rowCount(), secondRowNumber, matches, 0L);
        }

        private long emitMatchesForRow(
                FileChannel firstChannel,
                FirstFileIndex index,
                LineByteReader reader,
                int secondRowNumber,
                MessageDigest digest
        ) throws IOException {
            int contentLen = reader.trimmedLength();
            byte[] contentBytes = reader.lineBytes();
            RowFingerprint fingerprint = computeFingerprint(digest, contentBytes, contentLen);
            List<IndexedRow> candidates = index.byFingerprint().get(fingerprint);
            if (candidates == null) {
                return 0L;
            }

            long matched = 0L;
            for (IndexedRow candidate : candidates) {
                if (exactBytesMatch(firstChannel, candidate, contentBytes, contentLen)) {
                    matched++;
                    if (matchListener != null) {
                        matchListener.onMatch(new RowMatch(candidate.rowNumber(), secondRowNumber));
                    }
                }
            }
            return matched;
        }

        private void notifyProgress(
                ComparePhase phase,
                int rowNumber,
                long readBytes,
                long totalBytes,
                int basePercent
        ) {
            if (progressListener != null) {
                int percent = computePhasePercent(readBytes, totalBytes, basePercent);
                progressListener.onProgress(new CompareProgress(phase, rowNumber, percent));
            }
        }
    }

    private static final class LineByteReader implements AutoCloseable {
        private final InputStream input;
        private final ReusableByteBuffer lineBuffer = new ReusableByteBuffer(INITIAL_LINE_BUFFER_BYTES);
        private long bytesRead;
        private long currentLineStartOffset;
        private int currentTrimmedLength;

        private LineByteReader(Path file) throws IOException {
            this.input = new BufferedInputStream(Files.newInputStream(file), STREAM_BUFFER_BYTES);
        }

        @Override
        public void close() throws IOException {
            input.close();
        }

        private boolean nextLine() throws IOException {
            lineBuffer.reset();
            currentLineStartOffset = bytesRead;

            int value = input.read();
            if (value == -1) {
                return false;
            }

            while (value != -1) {
                bytesRead++;
                if (value == BYTE_LF) {
                    break;
                }
                lineBuffer.write(value);
                value = input.read();
            }

            int len = lineBuffer.size();
            byte[] raw = lineBuffer.rawBuffer();
            if (len > 0 && raw[len - 1] == BYTE_CR) {
                len--;
            }
            currentTrimmedLength = len;
            return true;
        }

        private byte[] lineBytes() {
            return lineBuffer.rawBuffer();
        }

        private int trimmedLength() {
            return currentTrimmedLength;
        }

        private long lineStartOffset() {
            return currentLineStartOffset;
        }

        private long bytesRead() {
            return bytesRead;
        }
    }

    private static final class ReusableByteBuffer extends ByteArrayOutputStream {
        private ReusableByteBuffer(int size) {
            super(size);
        }

        private byte[] rawBuffer() {
            return buf;
        }
    }
}
