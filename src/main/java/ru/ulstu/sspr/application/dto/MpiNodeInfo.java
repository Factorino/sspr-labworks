package ru.ulstu.sspr.application.dto;

import java.util.Objects;

/**
 * Node and peer identity captured during MPI handshake.
 */
public record MpiNodeInfo(
        int rank,
        int worldSize,
        String localNode,
        String peerNode,
        int rowsProcessedLocally
) {
    private static final String ERR_NULL_NODE = "Node names must not be null";
    private static final String ERR_INVALID_RANK = "Invalid MPI rank or world size";

    public MpiNodeInfo {
        Objects.requireNonNull(localNode, ERR_NULL_NODE);
        Objects.requireNonNull(peerNode, ERR_NULL_NODE);
        if (rank < 0 || worldSize < 2 || rank >= worldSize || rowsProcessedLocally < 0) {
            throw new IllegalArgumentException(ERR_INVALID_RANK);
        }
    }
}
