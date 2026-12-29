package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.CompareProgress;

/**
 * Incremental progress callback during matrix text-file comparison.
 */
@FunctionalInterface
public interface CompareProgressListener {
    void onProgress(CompareProgress progress);
}
