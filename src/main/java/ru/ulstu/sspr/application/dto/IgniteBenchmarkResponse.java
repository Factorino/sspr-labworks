package ru.ulstu.sspr.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * Aggregated result of running Variant 20 row sorting on an Apache Ignite cluster.
 */
public record IgniteBenchmarkResponse(
        GridMatrixShapeDto matrix,
        GridTimingDto timing,
        int serverNodeCount,
        boolean sortedValid,
        boolean matchesSequential,
        List<GridNodeMetrics> nodeMetrics
) {
    private static final String ERR_NULL_FIELD = "Response fields must not be null";
    private static final String ERR_NON_POSITIVE_NODES = "serverNodeCount must be positive";

    public IgniteBenchmarkResponse {
        Objects.requireNonNull(matrix, ERR_NULL_FIELD);
        Objects.requireNonNull(timing, ERR_NULL_FIELD);
        Objects.requireNonNull(nodeMetrics, ERR_NULL_FIELD);
        if (serverNodeCount <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_NODES);
        }
        nodeMetrics = List.copyOf(nodeMetrics);
    }
}
