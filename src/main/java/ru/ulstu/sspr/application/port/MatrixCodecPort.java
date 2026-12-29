package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Port for encoding and decoding matrices and computation responses in wire/CLI text formats.
 */
public interface MatrixCodecPort {
    String encodeMatrix(Matrix matrix);

    Matrix decodeMatrix(String payload);

    Matrix parseInlineMatrix(String spec);

    String encodeResponse(ComputeResponse response);

    ComputeResponse decodeResponse(String payload);
}
