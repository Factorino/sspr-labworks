package ru.ulstu.sspr.unit.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.ulstu.sspr.application.dto.CompareFilesRequest;
import ru.ulstu.sspr.application.dto.CompareFilesResponse;
import ru.ulstu.sspr.application.dto.ComparePhase;
import ru.ulstu.sspr.application.dto.CompareProgress;
import ru.ulstu.sspr.application.dto.RowMatch;
import ru.ulstu.sspr.application.dto.SaveMatrixRequest;
import ru.ulstu.sspr.application.interactor.CompareMatrixFilesInteractor;
import ru.ulstu.sspr.application.interactor.SaveMatrixToFileInteractor;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.storage.StreamingMatrixFileComparator;
import ru.ulstu.sspr.infrastructure.storage.TextFileMatrixStorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreamingMatrixFileComparatorTest {
    private final TextFileMatrixStorage storage = new TextFileMatrixStorage();
    private final StreamingMatrixFileComparator comparator = new StreamingMatrixFileComparator();
    private final SystemExecutionTimer timer = new SystemExecutionTimer();

    @Test
    void streamsMatchesInRealTimeAcrossDifferentRowIndicesAndDuplicateRows(@TempDir Path tempDir) {
        SaveMatrixToFileInteractor saveInteractor = new SaveMatrixToFileInteractor(storage, timer);
        CompareMatrixFilesInteractor compareInteractor = new CompareMatrixFilesInteractor(comparator, timer);

        Matrix first = new IntMatrix(new int[][]{
                {1, 2, 3},
                {7, 8, 9},
                {1, 2, 3},
                {4, 5, 6}
        });
        Matrix second = new IntMatrix(new int[][]{
                {9, 9, 9},
                {4, 5, 6},
                {1, 2, 3}
        });

        Path file1 = tempDir.resolve("m1.txt");
        Path file2 = tempDir.resolve("m2.txt");
        saveInteractor.execute(new SaveMatrixRequest(first, file1));
        saveInteractor.execute(new SaveMatrixRequest(second, file2));

        List<RowMatch> liveMatches = new ArrayList<>();
        List<CompareProgress> progressEvents = new ArrayList<>();

        CompareFilesResponse response = compareInteractor.execute(
                new CompareFilesRequest(file1, file2),
                liveMatches::add,
                progressEvents::add
        );

        assertEquals(4, response.firstFileRows());
        assertEquals(3, response.secondFileRows());
        assertEquals(3L, response.matchesFound());
        assertTrue(response.elapsedNanos() >= 0L);
        assertEquals(
                List.of(
                        new RowMatch(4, 2),
                        new RowMatch(1, 3),
                        new RowMatch(3, 3)
                ),
                liveMatches
        );
        assertTrue(progressEvents.stream().anyMatch(p -> p.phase() == ComparePhase.INDEXING_FIRST));
        assertTrue(progressEvents.stream().anyMatch(p -> p.phase() == ComparePhase.COMPARING_SECOND));
    }

    @Test
    void matchesIdenticalRowsAcrossLfAndCrLfLineEndings(@TempDir Path tempDir) throws IOException {
        Path unixFile = tempDir.resolve("unix.txt");
        Path windowsFile = tempDir.resolve("windows.txt");
        Files.writeString(unixFile, "10 20 30\n40 50 60\n", StandardCharsets.UTF_8);
        Files.writeString(windowsFile, "99 99 99\r\n10 20 30\r\n", StandardCharsets.UTF_8);

        List<RowMatch> matches = new ArrayList<>();
        CompareFilesResponse response = comparator.compareRowByRow(
                new CompareFilesRequest(unixFile, windowsFile),
                matches::add,
                null
        );

        assertEquals(1L, response.matchesFound());
        assertEquals(List.of(new RowMatch(1, 2)), matches);
    }

    @Test
    void rejectsMissingFilesAndStopsOnThreadInterrupt(@TempDir Path tempDir) throws IOException {
        Path existing = tempDir.resolve("existing.txt");
        Path missing = tempDir.resolve("missing.txt");
        Files.writeString(existing, "1 2 3\n", StandardCharsets.UTF_8);

        assertThrows(
                IllegalArgumentException.class,
                () -> comparator.compareRowByRow(new CompareFilesRequest(existing, missing), null, null)
        );

        Thread.currentThread().interrupt();
        try {
            assertThrows(
                    CancellationException.class,
                    () -> comparator.compareRowByRow(new CompareFilesRequest(existing, existing), null, null)
            );
        } finally {
            Thread.interrupted();
        }
    }
}
