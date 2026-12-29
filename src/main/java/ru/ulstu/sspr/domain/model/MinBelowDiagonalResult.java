package ru.ulstu.sspr.domain.model;

/**
 * Result of finding the minimum element strictly below the main diagonal (row > column).
 */
public record MinBelowDiagonalResult(
        double value,
        int row,
        int column,
        int elementsChecked
) {
}
