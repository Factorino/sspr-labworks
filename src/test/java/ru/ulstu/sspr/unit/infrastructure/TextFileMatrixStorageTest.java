package ru.ulstu.sspr.unit.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.infrastructure.storage.TextFileMatrixStorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFileMatrixStorageTest {
    private final TextFileMatrixStorage storage = new TextFileMatrixStorage();

    @Test
    void writesIntegerAndFractionalMatricesOneRowPerLine(@TempDir Path tempDir) throws IOException {
        Matrix intMatrix = new IntMatrix(new int[][]{
                {1, -2, 3},
                {4, 0, 5}
        });
        Path intFile = tempDir.resolve("int-matrix.txt");
        AtomicInteger progressCalls = new AtomicInteger();

        long bytes = storage.saveToTextFile(intMatrix, intFile, (done, total) -> progressCalls.incrementAndGet());

        assertTrue(bytes > 0L);
        assertEquals(2, progressCalls.get());
        assertEquals(List.of("1 -2 3", "4 0 5"), Files.readAllLines(intFile, StandardCharsets.UTF_8));

        Matrix doubleMatrix = new DoubleMatrix(new double[][]{
                {-0.0, 1.5},
                {2.25, -3.0}
        });
        Path doubleFile = tempDir.resolve("double-matrix.txt");

        storage.saveToTextFile(doubleMatrix, doubleFile, null);

        assertEquals(List.of("0.00 1.50", "2.25 -3.00"), Files.readAllLines(doubleFile, StandardCharsets.UTF_8));
    }

    @Test
    void removesPartialFileWhenExportIsCancelled(@TempDir Path tempDir) {
        Matrix matrix = new IntMatrix(new int[][]{{1, 2}, {3, 4}});
        Path target = tempDir.resolve("cancelled.txt");

        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> storage.saveToTextFile(matrix, target, null));
        } finally {
            Thread.interrupted();
        }

        assertFalse(Files.exists(target));
    }
}
