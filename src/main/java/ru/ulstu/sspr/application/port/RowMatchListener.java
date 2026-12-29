package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.RowMatch;

/**
 * Real-time callback invoked whenever matching rows are found during comparison.
 */
@FunctionalInterface
public interface RowMatchListener {
    void onMatch(RowMatch match);
}
