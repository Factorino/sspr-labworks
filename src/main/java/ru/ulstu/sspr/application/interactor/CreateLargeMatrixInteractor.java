package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.GenerateMatrixResponse;
import ru.ulstu.sspr.application.dto.MatrixStorageMode;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixFactoryPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;

/**
 * Interactor executing scalable large-matrix generation with storage selection and timing.
 */
public final class CreateLargeMatrixInteractor implements Interactor<MatrixGenerationSpec, GenerateMatrixResponse> {
    private static final String GENERATION_LABEL = "generate";

    private static final String ERR_NULL_FACTORY = "matrixFactory must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_SPEC = "spec must not be null";

    private final MatrixFactoryPort matrixFactory;
    private final ExecutionTimerPort executionTimer;

    public CreateLargeMatrixInteractor(
            MatrixFactoryPort matrixFactory,
            ExecutionTimerPort executionTimer
    ) {
        this.matrixFactory = Objects.requireNonNull(matrixFactory, ERR_NULL_FACTORY);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    @Override
    public GenerateMatrixResponse execute(MatrixGenerationSpec request) {
        return execute(request, null);
    }

    public GenerateMatrixResponse execute(
            MatrixGenerationSpec request,
            GenerationProgressListener progressListener
    ) {
        Objects.requireNonNull(request, ERR_NULL_SPEC);

        MatrixStorageMode storageMode = matrixFactory.selectStorageMode(request);
        TimedResult<Matrix> timed = executionTimer.measure(
                GENERATION_LABEL,
                () -> matrixFactory.create(request, progressListener)
        );

        return new GenerateMatrixResponse(timed.value(), storageMode, timed.elapsedNanos());
    }
}
