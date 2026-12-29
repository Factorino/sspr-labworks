package ru.ulstu.sspr.unit.presentation;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.application.interactor.CompareConcurrencySortersInteractor;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.ForkJoinMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.ThreadPoolMatrixRowSorter;
import ru.ulstu.sspr.presentation.cli.ConcurrencyBenchmarkRunner;
import ru.ulstu.sspr.presentation.cli.ConcurrencyCliConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcurrencyBenchmarkRunnerTest {
    @Test
    void parsesCliFlagsAndRejectsUnknownOrIncompleteArguments() {
        ConcurrencyCliConfig config = ConcurrencyCliConfig.parse(new String[]{
                "--rows", "1500",
                "--cols", "1001",
                "--min", "-50",
                "--max", "50",
                "--fractional",
                "--threads", "4",
                "--seed", "99",
                "--warmup", "2"
        });

        assertFalse(config.helpRequested());
        BenchmarkComparisonRequest request = config.request();
        assertEquals(1500, request.spec().rows());
        assertEquals(1001, request.spec().cols());
        assertTrue(request.spec().fractional());
        assertEquals(4, request.threads());
        assertEquals(99L, request.spec().seed());
        assertEquals(2, request.warmupRuns());

        assertTrue(ConcurrencyCliConfig.parse(new String[]{"--help"}).helpRequested());
        assertThrows(IllegalArgumentException.class, () -> ConcurrencyCliConfig.parse(new String[]{"--unknown"}));
        assertThrows(IllegalArgumentException.class, () -> ConcurrencyCliConfig.parse(new String[]{"--size"}));
        assertThrows(IllegalArgumentException.class, () -> ConcurrencyCliConfig.parse(new String[]{"--threads", "abc"}));
    }

    @Test
    void rendersStructuredComparisonReportToPrintStream() {
        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        SystemExecutionTimer timer = new SystemExecutionTimer();
        SequentialMatrixRowSorter sequential = new SequentialMatrixRowSorter(sortService);

        try (ThreadPoolMatrixRowSorter pool = new ThreadPoolMatrixRowSorter(sortService, 2);
             ForkJoinMatrixRowSorter forkJoin = new ForkJoinMatrixRowSorter(sortService, 2)) {
            CompareConcurrencySortersInteractor interactor = new CompareConcurrencySortersInteractor(
                    generator,
                    sortService,
                    timer,
                    List.of(sequential, pool, forkJoin)
            );
            ConcurrencyBenchmarkRunner runner = new ConcurrencyBenchmarkRunner(interactor);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);

            ConcurrencyCliConfig config = ConcurrencyCliConfig.parse(new String[]{
                    "--rows", "400", "--cols", "10", "--threads", "2", "--warmup", "0"
            });
            runner.run(config.request(), out);

            String report = buffer.toString(StandardCharsets.UTF_8);
            assertTrue(report.contains(SequentialMatrixRowSorter.ALGORITHM_NAME));
            assertTrue(report.contains(ThreadPoolMatrixRowSorter.ALGORITHM_NAME));
            assertTrue(report.contains(ForkJoinMatrixRowSorter.ALGORITHM_NAME));
            assertTrue(report.contains("ДА"));
        }
    }
}
