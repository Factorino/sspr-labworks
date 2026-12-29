package ru.ulstu.sspr.main;

import java.util.List;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.application.interactor.CompareConcurrencySortersInteractor;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.ForkJoinMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.ThreadPoolMatrixRowSorter;
import ru.ulstu.sspr.presentation.cli.ConcurrencyBenchmarkRunner;
import ru.ulstu.sspr.presentation.cli.ConcurrencyCliConfig;

/**
 * Composition root for Lab 2.3 comparing sequential, ThreadPoolExecutor, and
 * ForkJoinPool implementations of Variant 20 matrix row sorting.
 */
public final class Application {
    private static final int EXIT_ERROR = 1;

    private Application() {
    }

    public static void main(String[] args) {
        ConcurrencyCliConfig config;
        try {
            config = ConcurrencyCliConfig.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            ConcurrencyBenchmarkRunner.printUsage(System.err);
            System.exit(EXIT_ERROR);
            return;
        }

        if (config.helpRequested()) {
            ConcurrencyBenchmarkRunner.printUsage(System.out);
            return;
        }

        BenchmarkComparisonRequest request = config.request();
        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        ExecutionTimerPort timer = new SystemExecutionTimer();
        MatrixRowSortPort sequentialSorter = new SequentialMatrixRowSorter(sortService);

        try (ThreadPoolMatrixRowSorter threadPoolSorter = new ThreadPoolMatrixRowSorter(sortService, request.threads());
             ForkJoinMatrixRowSorter forkJoinSorter = new ForkJoinMatrixRowSorter(sortService, request.threads())) {
            CompareConcurrencySortersInteractor interactor = new CompareConcurrencySortersInteractor(
                    generator,
                    sortService,
                    timer,
                    List.of(sequentialSorter, threadPoolSorter, forkJoinSorter)
            );

            ConcurrencyBenchmarkRunner runner = new ConcurrencyBenchmarkRunner(interactor);
            runner.run(request, System.out);
        }
    }
}
