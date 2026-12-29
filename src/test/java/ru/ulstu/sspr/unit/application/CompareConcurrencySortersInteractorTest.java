package ru.ulstu.sspr.unit.application;

import java.util.List;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.application.dto.BenchmarkComparisonResponse;
import ru.ulstu.sspr.application.interactor.CompareConcurrencySortersInteractor;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.ForkJoinMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.ThreadPoolMatrixRowSorter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompareConcurrencySortersInteractorTest {
    @Test
    void benchmarksAllThreeSortersOnIdenticalCopiesAndVerifiesConsistency() {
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

            BenchmarkComparisonRequest request = new BenchmarkComparisonRequest(
                    new MatrixGenerationSpec(600, 12, -100, 100, false, 42L),
                    2,
                    1
            );

            BenchmarkComparisonResponse response = interactor.execute(request);

            assertEquals(3, response.entries().size());
            assertEquals(SequentialMatrixRowSorter.ALGORITHM_NAME, response.entries().get(0).algorithmName());
            assertEquals(ThreadPoolMatrixRowSorter.ALGORITHM_NAME, response.entries().get(1).algorithmName());
            assertEquals(ForkJoinMatrixRowSorter.ALGORITHM_NAME, response.entries().get(2).algorithmName());
            assertTrue(response.allValidAndIdentical());
            assertTrue(response.generationNanos() >= 0L);
            assertTrue(response.copyNanos() >= 0L);
        }
    }
}
