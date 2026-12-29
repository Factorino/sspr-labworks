package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.RemoteComputeResponse;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Outgoing port for delegating matrix computation to a remote compute service.
 */
public interface MatrixComputePort {
    RemoteComputeResponse compute(Matrix matrix);
}
