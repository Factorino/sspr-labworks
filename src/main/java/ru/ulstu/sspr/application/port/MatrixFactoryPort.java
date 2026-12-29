package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.MatrixStorageMode;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;

/**
 * Outgoing port for creating matrices using either in-memory or disk-backed storage
 * depending on matrix size.
 */
public interface MatrixFactoryPort {
    MatrixStorageMode selectStorageMode(MatrixGenerationSpec spec);

    Matrix create(MatrixGenerationSpec spec, GenerationProgressListener progressListener);
}
