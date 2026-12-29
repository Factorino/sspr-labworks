package ru.ulstu.sspr.unit.application;

import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.SortMatrixResponse;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.interactor.GenerateMatrixInteractor;
import ru.ulstu.sspr.application.interactor.SortMatrixRowsInteractor;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InteractorTest {
    private static final double EPSILON = 1e-9;
    private static final long FIXED_DURATION_NANOS = 12_500_000L;

    @Test
    void sortInteractorDelegatesTimingToPortDeterministically() {
        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        ExecutionTimerPort fixedTimer = new ExecutionTimerPort() {
            @Override
            public <T> TimedResult<T> measure(String label, Supplier<T> action) {
                return new TimedResult<>(label, action.get(), FIXED_DURATION_NANOS);
            }
        };

        GenerateMatrixInteractor generateInteractor = new GenerateMatrixInteractor(generator);
        SortMatrixRowsInteractor sortInteractor = new SortMatrixRowsInteractor(
                new SequentialMatrixRowSorter(sortService),
                fixedTimer
        );

        Matrix generated = generateInteractor.execute(
                new MatrixGenerationSpec(64, 16, -100.0, 100.0, true, 12345L)
        );
        SortMatrixResponse response = sortInteractor.execute(generated);

        assertEquals(SequentialMatrixRowSorter.ALGORITHM_NAME, response.algorithmName());
        assertEquals(FIXED_DURATION_NANOS, response.elapsedNanos());
        assertEquals(12.5, response.elapsedMillis(), EPSILON);
        assertTrue(sortService.isSortedByFirstElement(response.sortedMatrix()));
    }

    @Test
    void sortInteractorWorksWithSystemExecutionTimer() {
        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        SortMatrixRowsInteractor sortInteractor = new SortMatrixRowsInteractor(
                new SequentialMatrixRowSorter(sortService),
                new SystemExecutionTimer()
        );

        Matrix generated = generator.generate(MatrixGenerationSpec.square(32, -50, 50, false, 7L));
        SortMatrixResponse response = sortInteractor.execute(generated);

        assertEquals(SequentialMatrixRowSorter.ALGORITHM_NAME, response.algorithmName());
        assertTrue(response.elapsedNanos() >= 0L);
        assertTrue(sortService.isSortedByFirstElement(response.sortedMatrix()));
    }
}
