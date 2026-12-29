package ru.ulstu.sspr.application.dto;

import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;

/**
 * Application-level response DTO for minimum-below-diagonal computation.
 */
public record ComputeResponse(
        double value,
        int row,
        int column,
        int elementsChecked
) {
    public static ComputeResponse from(MinBelowDiagonalResult result) {
        return new ComputeResponse(
                result.value(),
                result.row(),
                result.column(),
                result.elementsChecked()
        );
    }

    public MinBelowDiagonalResult toDomainResult() {
        return new MinBelowDiagonalResult(value, row, column, elementsChecked);
    }
}
