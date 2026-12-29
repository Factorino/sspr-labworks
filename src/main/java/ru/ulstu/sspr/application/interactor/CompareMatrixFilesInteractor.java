package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.CompareFilesRequest;
import ru.ulstu.sspr.application.dto.CompareFilesResponse;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.CompareProgressListener;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixFileComparePort;
import ru.ulstu.sspr.application.port.RowMatchListener;

/**
 * Interactor executing streaming row-by-row comparison of two text-file matrices
 * with real-time match notifications and execution-time measurement.
 */
public final class CompareMatrixFilesInteractor implements Interactor<CompareFilesRequest, CompareFilesResponse> {
    private static final String COMPARE_LABEL = "compare-text-files";

    private static final String ERR_NULL_COMPARATOR = "comparePort must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_REQUEST = "request must not be null";

    private final MatrixFileComparePort comparePort;
    private final ExecutionTimerPort executionTimer;

    public CompareMatrixFilesInteractor(
            MatrixFileComparePort comparePort,
            ExecutionTimerPort executionTimer
    ) {
        this.comparePort = Objects.requireNonNull(comparePort, ERR_NULL_COMPARATOR);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    @Override
    public CompareFilesResponse execute(CompareFilesRequest request) {
        return execute(request, null, null);
    }

    public CompareFilesResponse execute(
            CompareFilesRequest request,
            RowMatchListener matchListener,
            CompareProgressListener progressListener
    ) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        TimedResult<CompareFilesResponse> timed = executionTimer.measure(
                COMPARE_LABEL,
                () -> comparePort.compareRowByRow(request, matchListener, progressListener)
        );
        CompareFilesResponse raw = timed.value();

        return new CompareFilesResponse(
                raw.firstFileRows(),
                raw.secondFileRows(),
                raw.matchesFound(),
                timed.elapsedNanos()
        );
    }
}
