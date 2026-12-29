package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Summary DTO produced by each MPI process after distributed Variant 20 row sorting.
 */
public record MpiSortResponse(
        MpiNodeInfo nodeInfo,
        MpiTimingMetrics timing,
        boolean sortedValid,
        boolean matchesSequential
) {
    private static final String ERR_NULL_NODE_INFO = "nodeInfo must not be null";
    private static final String ERR_NULL_TIMING = "timing must not be null";

    public MpiSortResponse {
        Objects.requireNonNull(nodeInfo, ERR_NULL_NODE_INFO);
        Objects.requireNonNull(timing, ERR_NULL_TIMING);
    }

    public boolean isCoordinator() {
        return nodeInfo.rank() == 0;
    }
}
