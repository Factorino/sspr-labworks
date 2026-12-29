package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.SortMatrixResponse;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Interactor executing Variant 20 matrix row sorting with execution-time measurement.
 */
public final class SortMatrixRowsInteractor implements Interactor<Matrix, SortMatrixResponse> {
    private static final String ERR_NULL_SORTER = "rowSortPort must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_MATRIX = "matrix must not be null";

    private final MatrixRowSortPort rowSortPort;
    private final ExecutionTimerPort executionTimer;

    public SortMatrixRowsInteractor(
            MatrixRowSortPort rowSortPort,
            ExecutionTimerPort executionTimer
    ) {
        this.rowSortPort = Objects.requireNonNull(rowSortPort, ERR_NULL_SORTER);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    @Override
    public SortMatrixResponse execute(Matrix request) {
        Objects.requireNonNull(request, ERR_NULL_MATRIX);

        TimedResult<Matrix> timed = executionTimer.measure(
                rowSortPort.algorithmName(),
                () -> rowSortPort.sortRows(request)
        );

        return SortMatrixResponse.from(timed);
    }
}
