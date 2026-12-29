package ru.ulstu.sspr.infrastructure.parallel;

import java.util.Objects;

import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Single-threaded {@link MatrixRowSortPort} adapter delegating to {@link MatrixRowSortService}.
 */
public final class SequentialMatrixRowSorter implements MatrixRowSortPort {
    public static final String ALGORITHM_NAME = "sequential";

    private static final String ERR_NULL_SERVICE = "sortService must not be null";

    private final MatrixRowSortService sortService;

    public SequentialMatrixRowSorter(MatrixRowSortService sortService) {
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SERVICE);
    }

    @Override
    public String algorithmName() {
        return ALGORITHM_NAME;
    }

    @Override
    public Matrix sortRows(Matrix matrix) {
        return sortService.sortRowsByFirstElement(matrix);
    }
}
