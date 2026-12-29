package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Worker-side interactor sorting a matrix row chunk in place with timing measurement.
 */
public final class SortChunkInteractor implements Interactor<double[][], TimedResult<double[][]>> {
    private static final String SORT_CHUNK_LABEL = "worker-sort-chunk";

    private static final String ERR_NULL_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_CHUNK = "chunkRows must not be null";

    private final MatrixRowSortService sortService;
    private final ExecutionTimerPort executionTimer;

    public SortChunkInteractor(
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer
    ) {
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SERVICE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    @Override
    public TimedResult<double[][]> execute(double[][] chunkRows) {
        Objects.requireNonNull(chunkRows, ERR_NULL_CHUNK);
        return executionTimer.measure(SORT_CHUNK_LABEL, () -> {
            sortService.sortRowsInPlace(chunkRows);
            return chunkRows;
        });
    }
}
