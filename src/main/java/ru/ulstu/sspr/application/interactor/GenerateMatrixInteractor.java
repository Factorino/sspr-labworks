package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;
import ru.ulstu.sspr.domain.service.MatrixGenerator;

/**
 * Interactor executing automatic matrix generation for Part 2 labs.
 */
public final class GenerateMatrixInteractor implements Interactor<MatrixGenerationSpec, Matrix> {
    private static final String ERR_NULL_GENERATOR = "matrixGenerator must not be null";

    private final MatrixGenerator matrixGenerator;

    public GenerateMatrixInteractor(MatrixGenerator matrixGenerator) {
        this.matrixGenerator = Objects.requireNonNull(matrixGenerator, ERR_NULL_GENERATOR);
    }

    @Override
    public Matrix execute(MatrixGenerationSpec request) {
        return matrixGenerator.generate(request);
    }

    public Matrix execute(MatrixGenerationSpec request, GenerationProgressListener progressListener) {
        return matrixGenerator.generate(request, progressListener);
    }
}
