package ru.ulstu.sspr.unit.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.storage.PagedFileMatrix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PagedFileMatrixTest {
    private static final double EPSILON = 1e-9;

    private final MatrixGenerator inMemoryGenerator = new MatrixGenerator();
    private final MatrixRowSortService sortService = new MatrixRowSortService();

    @Test
    void integerPagedMatrixMatchesInMemoryGeneratorAndCleansUpBackingFile() throws IOException {
        MatrixGenerationSpec spec = new MatrixGenerationSpec(12, 2_200, -500, 500, false, 2026L);
        Matrix expected = inMemoryGenerator.generate(spec);
        AtomicInteger progressCalls = new AtomicInteger();

        Path backingFile;
        try (PagedFileMatrix paged = PagedFileMatrix.generate(spec, (done, total) -> progressCalls.incrementAndGet())) {
            backingFile = paged.backingFilePath();
            assertTrue(Files.exists(backingFile));
            assertEquals(12, progressCalls.get());
            assertFalse(paged.isFractional());

            for (int r = 0; r < spec.rows(); r++) {
                assertEquals(expected.firstElement(r), paged.firstElement(r), EPSILON);
                assertEquals(expected.get(r, 0), paged.get(r, 0), EPSILON);
                assertEquals(expected.get(r, 1_024), paged.get(r, 1_024), EPSILON);
                assertEquals(expected.get(r, 2_199), paged.get(r, 2_199), EPSILON);
            }
            assertArrayEquals(expected.copyRow(5), paged.copyRow(5), EPSILON);
        }

        assertFalse(Files.exists(backingFile));
    }

    @Test
    void fractionalPagedMatrixSupportsVariant20SortingAndIndependentCopy() throws IOException {
        MatrixGenerationSpec spec = new MatrixGenerationSpec(30, 1_100, -10.5, 10.5, true, 77L);

        try (PagedFileMatrix paged = PagedFileMatrix.generate(spec, null);
             PagedFileMatrix copied = paged.copy()) {
            assertTrue(paged.isFractional());
            assertArrayEquals(paged.copyRow(0), copied.copyRow(0), EPSILON);

            Matrix sorted = sortService.sortRowsByFirstElement(paged);
            assertTrue(sortService.isSortedByFirstElement(sorted));
            assertEquals(30, sorted.rows());
            assertEquals(1_100, sorted.cols());
        }
    }

    @Test
    void stopsCleanlyWhenGeneratingThreadIsInterrupted() {
        MatrixGenerationSpec spec = new MatrixGenerationSpec(50, 50, -10, 10, false, 1L);
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> PagedFileMatrix.generate(spec, null));
        } finally {
            Thread.interrupted();
        }
    }
}
