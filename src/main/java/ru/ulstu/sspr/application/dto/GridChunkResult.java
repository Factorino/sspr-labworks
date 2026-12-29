package ru.ulstu.sspr.application.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * Serializable chunk-sort result returned by an Ignite compute job executing on a server node.
 * Implemented as a regular class rather than a Java record so Apache Ignite's BinaryMarshaller
 * can serialize it cleanly on Java 21.
 */
public final class GridChunkResult implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final String ERR_NULL_FIELD = "Chunk result fields must not be null";
    private static final String ERR_NEGATIVE_TIMING = "nodeSortNanos must not be negative";

    private final int partitionIndex;
    private final String nodeId;
    private final double[][] sortedRows;
    private final long nodeSortNanos;

    public GridChunkResult(int partitionIndex, String nodeId, double[][] sortedRows, long nodeSortNanos) {
        if (partitionIndex < 0) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
        this.partitionIndex = partitionIndex;
        this.nodeId = Objects.requireNonNull(nodeId, ERR_NULL_FIELD);
        this.sortedRows = Objects.requireNonNull(sortedRows, ERR_NULL_FIELD);
        if (nodeSortNanos < 0L) {
            throw new IllegalArgumentException(ERR_NEGATIVE_TIMING);
        }
        this.nodeSortNanos = nodeSortNanos;
    }

    public int partitionIndex() {
        return partitionIndex;
    }

    public String nodeId() {
        return nodeId;
    }

    public double[][] sortedRows() {
        return sortedRows;
    }

    public long nodeSortNanos() {
        return nodeSortNanos;
    }
}
