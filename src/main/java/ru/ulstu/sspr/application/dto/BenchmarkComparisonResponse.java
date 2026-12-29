package ru.ulstu.sspr.application.dto;

import java.util.List;
import java.util.Objects;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Aggregated result of running sequential, ThreadPoolExecutor, and ForkJoinPool
 * algorithms on identical copies of a pre-generated matrix.
 */
public record BenchmarkComparisonResponse(
        MatrixGenerationSpec spec,
        int threads,
        long generationNanos,
        long copyNanos,
        List<BenchmarkEntry> entries
) {
    private static final String ERR_NULL_SPEC = "spec must not be null";
    private static final String ERR_NULL_ENTRIES = "entries must not be null";
    private static final String ERR_INVALID_METRICS = "Benchmark metrics must be valid";

    public BenchmarkComparisonResponse {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        Objects.requireNonNull(entries, ERR_NULL_ENTRIES);
        if (threads <= 0 || generationNanos < 0L || copyNanos < 0L) {
            throw new IllegalArgumentException(ERR_INVALID_METRICS);
        }
        entries = List.copyOf(entries);
    }

    public boolean allValidAndIdentical() {
        for (BenchmarkEntry entry : entries) {
            if (!entry.sortedValid() || !entry.matchesBaseline()) {
                return false;
            }
        }
        return !entries.isEmpty();
    }
}
