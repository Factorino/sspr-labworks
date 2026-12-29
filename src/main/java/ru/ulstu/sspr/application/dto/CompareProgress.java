package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Incremental progress update reported during row-by-row file comparison.
 */
public record CompareProgress(
        ComparePhase phase,
        int processedRows,
        int percent
) {
    private static final int MIN_PERCENT = 0;
    private static final int MAX_PERCENT = 100;

    private static final String ERR_NULL_PHASE = "phase must not be null";
    private static final String ERR_INVALID_PROGRESS = "Progress metrics out of range";

    public CompareProgress {
        Objects.requireNonNull(phase, ERR_NULL_PHASE);
        if (processedRows < 0 || percent < MIN_PERCENT || percent > MAX_PERCENT) {
            throw new IllegalArgumentException(ERR_INVALID_PROGRESS);
        }
    }
}
