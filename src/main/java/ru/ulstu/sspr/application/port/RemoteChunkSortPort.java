package ru.ulstu.sspr.application.port;

import java.util.concurrent.CompletableFuture;

import ru.ulstu.sspr.application.dto.RemoteChunkSortResult;

/**
 * Outgoing port for asynchronously invoking remote worker services to sort
 * matrix row chunks according to Variant 20.
 */
@FunctionalInterface
public interface RemoteChunkSortPort {
    CompletableFuture<RemoteChunkSortResult> sortChunkAsync(
            String workerEndpoint,
            double[][] chunkRows,
            int cols
    );
}
