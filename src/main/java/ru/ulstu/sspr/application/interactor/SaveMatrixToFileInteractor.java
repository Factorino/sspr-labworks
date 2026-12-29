package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.SaveMatrixRequest;
import ru.ulstu.sspr.application.dto.SaveMatrixResponse;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixTextFilePort;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;

/**
 * Interactor saving a matrix to a plain-text file with execution-time measurement.
 */
public final class SaveMatrixToFileInteractor implements Interactor<SaveMatrixRequest, SaveMatrixResponse> {
    private static final String SAVE_LABEL = "save-text-file";

    private static final String ERR_NULL_STORAGE = "textFilePort must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_REQUEST = "request must not be null";

    private final MatrixTextFilePort textFilePort;
    private final ExecutionTimerPort executionTimer;

    public SaveMatrixToFileInteractor(
            MatrixTextFilePort textFilePort,
            ExecutionTimerPort executionTimer
    ) {
        this.textFilePort = Objects.requireNonNull(textFilePort, ERR_NULL_STORAGE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    @Override
    public SaveMatrixResponse execute(SaveMatrixRequest request) {
        return execute(request, null);
    }

    public SaveMatrixResponse execute(
            SaveMatrixRequest request,
            GenerationProgressListener progressListener
    ) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        TimedResult<Long> timed = executionTimer.measure(
                SAVE_LABEL,
                () -> textFilePort.saveToTextFile(request.matrix(), request.targetFile(), progressListener)
        );

        return new SaveMatrixResponse(
                request.targetFile(),
                request.matrix().rows(),
                timed.value(),
                timed.elapsedNanos()
        );
    }
}
