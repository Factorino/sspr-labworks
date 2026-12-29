package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Outgoing port for delegating matrix computation to a remote or local compute backend.
 */
public interface MatrixComputePort {
    ComputeResponse compute(Matrix matrix);
}
