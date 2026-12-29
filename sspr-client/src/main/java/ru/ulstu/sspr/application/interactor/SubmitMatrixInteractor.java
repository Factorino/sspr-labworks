package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.RemoteComputeResponse;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Interactor submitting a matrix to the remote compute service via its outgoing port.
 */
public final class SubmitMatrixInteractor implements Interactor<Matrix, RemoteComputeResponse> {
    private static final String ERR_NULL_PORT = "computePort must not be null";
    private static final String ERR_NULL_MATRIX = "Matrix must not be null";

    private final MatrixComputePort computePort;

    public SubmitMatrixInteractor(MatrixComputePort computePort) {
        this.computePort = Objects.requireNonNull(computePort, ERR_NULL_PORT);
    }

    @Override
    public RemoteComputeResponse execute(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        return computePort.compute(matrix);
    }
}
