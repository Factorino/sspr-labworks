package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Per-partition execution metrics returned from an Apache Ignite server node.
 */
public record GridNodeMetrics(
        String nodeId,
        int rowsSorted,
        long nodeSortNanos
) {
    private static final String ERR_NULL_NODE = "nodeId must not be null";
    private static final String ERR_INVALID_METRICS = "Node metrics must not be negative";

    public GridNodeMetrics {
        Objects.requireNonNull(nodeId, ERR_NULL_NODE);
        if (rowsSorted < 0 || nodeSortNanos < 0L) {
            throw new IllegalArgumentException(ERR_INVALID_METRICS);
        }
    }
}
