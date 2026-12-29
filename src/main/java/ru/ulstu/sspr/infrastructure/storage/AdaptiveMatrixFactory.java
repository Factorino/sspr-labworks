package ru.ulstu.sspr.infrastructure.storage;

import java.util.Objects;
import java.util.concurrent.CancellationException;

import ru.ulstu.sspr.application.dto.MatrixStorageMode;
import ru.ulstu.sspr.application.port.MatrixFactoryPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.GenerationProgressListener;
import ru.ulstu.sspr.domain.service.MatrixGenerator;

/**
 * Adaptive {@link MatrixFactoryPort} selecting compact in-memory matrices for moderate
 * dimensions and disk-paged {@link PagedFileMatrix} storage for very large matrices
 * (such as 20000x20000 and higher).
 */
public final class AdaptiveMatrixFactory implements MatrixFactoryPort {
    public static final long DEFAULT_IN_MEMORY_ELEMENT_LIMIT = 25_000_000L;

    private static final String ERR_NULL_GENERATOR = "inMemoryGenerator must not be null";
    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_NEGATIVE_LIMIT = "inMemoryElementLimit must not be negative";
    private static final String ERR_CANCELLED = "Matrix generation was cancelled";

    private final MatrixGenerator inMemoryGenerator;
    private final long inMemoryElementLimit;

    public AdaptiveMatrixFactory(MatrixGenerator inMemoryGenerator) {
        this(inMemoryGenerator, DEFAULT_IN_MEMORY_ELEMENT_LIMIT);
    }

    public AdaptiveMatrixFactory(MatrixGenerator inMemoryGenerator, long inMemoryElementLimit) {
        this.inMemoryGenerator = Objects.requireNonNull(inMemoryGenerator, ERR_NULL_GENERATOR);
        if (inMemoryElementLimit < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_LIMIT);
        }
        this.inMemoryElementLimit = inMemoryElementLimit;
    }

    @Override
    public MatrixStorageMode selectStorageMode(MatrixGenerationSpec spec) {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        return spec.elementCount() <= inMemoryElementLimit
                ? MatrixStorageMode.IN_MEMORY
                : MatrixStorageMode.DISK_PAGED;
    }

    @Override
    public Matrix create(MatrixGenerationSpec spec, GenerationProgressListener progressListener) {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);

        if (selectStorageMode(spec) == MatrixStorageMode.DISK_PAGED) {
            return PagedFileMatrix.generate(spec, progressListener);
        }

        GenerationProgressListener interruptAwareListener = (completedRows, totalRows) -> {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException(ERR_CANCELLED);
            }
            if (progressListener != null) {
                progressListener.onProgress(completedRows, totalRows);
            }
        };

        return inMemoryGenerator.generate(spec, interruptAwareListener);
    }
}
