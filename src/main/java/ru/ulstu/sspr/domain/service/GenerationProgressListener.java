package ru.ulstu.sspr.domain.service;

/**
 * Callback notified as rows of a large matrix are generated.
 */
@FunctionalInterface
public interface GenerationProgressListener {
    void onProgress(int completedRows, int totalRows);
}
