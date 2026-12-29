package ru.ulstu.sspr.infrastructure.http;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import ru.ulstu.sspr.application.dto.RemoteChunkSortResult;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ChunkCodecPort;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.RemoteChunkSortPort;

/**
 * Asynchronous Spring {@link RestClient} adapter dispatching binary matrix chunks
 * to remote worker services via {@code @Async} and {@link CompletableFuture}.
 */
@Component
public class SpringAsyncChunkSortClient implements RemoteChunkSortPort {
    private static final String WORKER_SORT_PATH = "/api/v1/worker/sort-chunk";
    private static final String HEADER_WORKER_NODE = "X-Worker-Node";
    private static final String HEADER_WORKER_SORT_NANOS = "X-Worker-Sort-Nanos";
    private static final String UNKNOWN_NODE = "unknown";
    private static final String ROUND_TRIP_LABEL = "worker-http-rpc";
    private static final String TRAILING_SLASH = "/";

    private static final String ERR_NULL_CLIENT = "restClientBuilder must not be null";
    private static final String ERR_NULL_CODEC = "chunkCodec must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_EMPTY_BODY = "Worker service returned an empty body";

    private final RestClient restClient;
    private final ChunkCodecPort chunkCodec;
    private final ExecutionTimerPort executionTimer;

    public SpringAsyncChunkSortClient(
            RestClient.Builder restClientBuilder,
            ChunkCodecPort chunkCodec,
            ExecutionTimerPort executionTimer
    ) {
        this.restClient = Objects.requireNonNull(restClientBuilder, ERR_NULL_CLIENT).build();
        this.chunkCodec = Objects.requireNonNull(chunkCodec, ERR_NULL_CODEC);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
    }

    private static String normalizeBaseUrl(String baseUrl) {
        String trimmed = baseUrl.trim();
        return trimmed.endsWith(TRAILING_SLASH)
                ? trimmed.substring(0, trimmed.length() - 1)
                : trimmed;
    }

    private static long parseLongHeader(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(headerValue.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    @Async("workerTaskExecutor")
    @Override
    public CompletableFuture<RemoteChunkSortResult> sortChunkAsync(
            String workerEndpoint,
            double[][] chunkRows,
            int cols
    ) {
        String normalizedBase = normalizeBaseUrl(workerEndpoint);
        String targetUrl = normalizedBase + WORKER_SORT_PATH;
        byte[] payload = chunkCodec.encode(chunkRows, cols);

        TimedResult<ResponseEntity<byte[]>> rpcTimed = executionTimer.measure(
                ROUND_TRIP_LABEL,
                () -> restClient.post()
                        .uri(targetUrl)
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .accept(MediaType.APPLICATION_OCTET_STREAM)
                        .body(payload)
                        .retrieve()
                        .toEntity(byte[].class)
        );

        ResponseEntity<byte[]> response = rpcTimed.value();
        byte[] body = response.getBody();
        if (body == null || body.length == 0) {
            throw new IllegalStateException(ERR_EMPTY_BODY);
        }

        double[][] sortedRows = chunkCodec.decode(body);
        String workerNode = response.getHeaders().getFirst(HEADER_WORKER_NODE);
        long workerSortNanos = parseLongHeader(response.getHeaders().getFirst(HEADER_WORKER_SORT_NANOS));

        return CompletableFuture.completedFuture(new RemoteChunkSortResult(
                normalizedBase,
                workerNode == null ? UNKNOWN_NODE : workerNode,
                sortedRows,
                workerSortNanos,
                rpcTimed.elapsedNanos()
        ));
    }
}
