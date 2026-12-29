package ru.ulstu.sspr.application.interactor;

import java.util.Objects;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;
import ru.ulstu.sspr.domain.service.MatrixDiagonalService;

/**
 * Interactor executing Variant 10 minimum-below-diagonal computation.
 */
public final class FindMinBelowDiagonalInteractor implements Interactor<Matrix, ComputeResponse> {
    private static final String ERR_NULL_SERVICE = "diagonalService must not be null";

    private final MatrixDiagonalService diagonalService;

    public FindMinBelowDiagonalInteractor(MatrixDiagonalService diagonalService) {
        this.diagonalService = Objects.requireNonNull(diagonalService, ERR_NULL_SERVICE);
    }

    @Override
    public ComputeResponse execute(Matrix matrix) {
        MinBelowDiagonalResult result = diagonalService.findMinBelowMainDiagonal(matrix);
        return ComputeResponse.from(result);
    }
}
