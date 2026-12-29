package ru.ulstu.sspr.application.port;

import java.util.List;

import ru.ulstu.sspr.application.dto.GridChunkResult;

/**
 * Outgoing port abstracting GridGain / Apache Ignite distributed compute execution.
 */
public interface DistributedGridComputePort {
    int serverNodeCount();

    List<GridChunkResult> executeChunkSorts(List<double[][]> chunks);
}
