package ru.ulstu.sspr.application.port;

import java.nio.file.Path;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;

/**
 * Outgoing port for streaming a matrix to a plain-text file.
 */
@FunctionalInterface
public interface MatrixTextFilePort {
    long saveToTextFile(
            Matrix matrix,
            Path targetFile,
            GenerationProgressListener progressListener
    );
}
