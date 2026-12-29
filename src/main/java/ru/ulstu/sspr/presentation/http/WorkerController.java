package ru.ulstu.sspr.presentation.http;

import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.interactor.SortChunkInteractor;
import ru.ulstu.sspr.application.port.ChunkCodecPort;

/**
 * Worker REST service receiving binary matrix chunks, sorting rows by ascending
 * first elements (Variant 20), and returning sorted chunks with execution headers.
 */
@RestController
@RequestMapping("/api/v1/worker")
@Profile({"worker", "standalone"})
public class WorkerController {
    private static final String HEADER_WORKER_NODE = "X-Worker-Node";
    private static final String HEADER_WORKER_SORT_NANOS = "X-Worker-Sort-Nanos";
    private static final String HEADER_WORKER_ROWS = "X-Worker-Rows";
    private static final String STATUS_UP = "UP";
    private static final String ROLE_WORKER = "worker";

    private static final String ERR_NULL_INTERACTOR = "sortChunkInteractor must not be null";
    private static final String ERR_NULL_CODEC = "chunkCodec must not be null";

    private final SortChunkInteractor sortChunkInteractor;
    private final ChunkCodecPort chunkCodec;
    private final String nodeId;

    public WorkerController(
            SortChunkInteractor sortChunkInteractor,
            ChunkCodecPort chunkCodec,
            @Value("${sspr.node-id:worker-node}") String nodeId
    ) {
        this.sortChunkInteractor = Objects.requireNonNull(sortChunkInteractor, ERR_NULL_INTERACTOR);
        this.chunkCodec = Objects.requireNonNull(chunkCodec, ERR_NULL_CODEC);
        this.nodeId = nodeId;
    }

    @GetMapping("/health")
    public WorkerHealthResponse health() {
        return new WorkerHealthResponse(nodeId, ROLE_WORKER, STATUS_UP);
    }

    @PostMapping(
            value = "/sort-chunk",
            consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE,
            produces = MediaType.APPLICATION_OCTET_STREAM_VALUE
    )
    public ResponseEntity<byte[]> sortChunk(@RequestBody byte[] payload) {
        double[][] rows = chunkCodec.decode(payload);
        int cols = rows[0].length;
        TimedResult<double[][]> sorted = sortChunkInteractor.execute(rows);
        byte[] encoded = chunkCodec.encode(sorted.value(), cols);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HEADER_WORKER_NODE, nodeId)
                .header(HEADER_WORKER_SORT_NANOS, Long.toString(sorted.elapsedNanos()))
                .header(HEADER_WORKER_ROWS, Integer.toString(rows.length))
                .body(encoded);
    }

    public record WorkerHealthResponse(String nodeId, String role, String status) {
    }
}
