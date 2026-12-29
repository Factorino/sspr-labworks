package ru.ulstu.sspr.application.interactor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import ru.ulstu.sspr.application.dto.DistributedBenchmarkRequest;
import ru.ulstu.sspr.application.dto.DistributedBenchmarkResponse;
import ru.ulstu.sspr.application.dto.DistributedTimingDto;
import ru.ulstu.sspr.application.dto.MatrixShapeDto;
import ru.ulstu.sspr.application.dto.RemoteChunkSortResult;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.dto.WorkerChunkMetrics;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.RemoteChunkSortPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Coordinator-side interactor partitioning a generated matrix across remote worker
 * services, invoking them asynchronously in parallel, merging sorted chunks, and
 * measuring total distributed execution time.
 */
public final class DistributedBenchmarkInteractor
        implements Interactor<DistributedBenchmarkRequest, DistributedBenchmarkResponse> {
    private static final String LABEL_GENERATE = "soa-generate";
    private static final String LABEL_DISTRIBUTED = "soa-distributed-sort";
    private static final String LABEL_SEQUENTIAL = "soa-sequential-baseline";

    private static final String ERR_NULL_GENERATOR = "matrixGenerator must not be null";
    private static final String ERR_NULL_SORT_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_CLIENT = "remoteChunkSortPort must not be null";
    private static final String ERR_NULL_REQUEST = "request must not be null";

    private final MatrixGenerator matrixGenerator;
    private final MatrixRowSortService sortService;
    private final ExecutionTimerPort executionTimer;
    private final RemoteChunkSortPort remoteChunkSortPort;

    public DistributedBenchmarkInteractor(
            MatrixGenerator matrixGenerator,
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer,
            RemoteChunkSortPort remoteChunkSortPort
    ) {
        this.matrixGenerator = Objects.requireNonNull(matrixGenerator, ERR_NULL_GENERATOR);
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SORT_SERVICE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
        this.remoteChunkSortPort = Objects.requireNonNull(remoteChunkSortPort, ERR_NULL_CLIENT);
    }

    private static List<double[][]> splitRows(double[][] allRows, int parts) {
        int effectiveParts = Math.min(parts, allRows.length);
        List<double[][]> chunks = new ArrayList<>(effectiveParts);
        int baseSize = allRows.length / effectiveParts;
        int remainder = allRows.length % effectiveParts;
        int offset = 0;

        for (int i = 0; i < effectiveParts; i++) {
            int size = baseSize + (i < remainder ? 1 : 0);
            chunks.add(Arrays.copyOfRange(allRows, offset, offset + size));
            offset += size;
        }
        return chunks;
    }

    private static boolean rowsDeepEquals(double[][] first, double[][] second) {
        if (first.length != second.length) {
            return false;
        }
        for (int i = 0; i < first.length; i++) {
            if (!Arrays.equals(first[i], second[i])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public DistributedBenchmarkResponse execute(DistributedBenchmarkRequest request) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        MatrixGenerationSpec spec = request.spec();
        TimedResult<Matrix> generated = executionTimer.measure(
                LABEL_GENERATE,
                () -> matrixGenerator.generate(spec)
        );
        Matrix matrix = generated.value();
        double[][] allRows = matrix.toDoubleArray();
        List<double[][]> chunks = splitRows(allRows, request.workerEndpoints().size());

        List<WorkerChunkMetrics> workerMetrics = new ArrayList<>(chunks.size());
        TimedResult<double[][]> distributedTimed = executionTimer.measure(
                LABEL_DISTRIBUTED,
                () -> dispatchAndMerge(chunks, request.workerEndpoints(), spec.cols(), workerMetrics)
        );

        double[][] merged = distributedTimed.value();
        boolean sortedValid = sortService.isSortedByFirstElement(merged);
        long sequentialNanos = 0L;
        boolean matchesSequential = true;

        if (request.compareSequential()) {
            double[][] baselineCopy = matrix.toDoubleArray();
            TimedResult<Void> baselineTimed = executionTimer.measure(
                    LABEL_SEQUENTIAL,
                    () -> sortService.sortRowsInPlace(baselineCopy)
            );
            sequentialNanos = baselineTimed.elapsedNanos();
            matchesSequential = rowsDeepEquals(baselineCopy, merged);
        }

        return new DistributedBenchmarkResponse(
                new MatrixShapeDto(spec.rows(), spec.cols(), spec.fractional()),
                new DistributedTimingDto(generated.elapsedNanos(), distributedTimed.elapsedNanos(), sequentialNanos),
                sortedValid,
                matchesSequential,
                workerMetrics
        );
    }

    private double[][] dispatchAndMerge(
            List<double[][]> chunks,
            List<String> workerEndpoints,
            int cols,
            List<WorkerChunkMetrics> metricsOut
    ) {
        List<CompletableFuture<RemoteChunkSortResult>> futures = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            String endpoint = workerEndpoints.get(i);
            futures.add(remoteChunkSortPort.sortChunkAsync(endpoint, chunks.get(i), cols));
        }

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        List<double[][]> sortedChunks = new ArrayList<>(futures.size());
        for (CompletableFuture<RemoteChunkSortResult> future : futures) {
            RemoteChunkSortResult result = future.join();
            sortedChunks.add(result.sortedRows());
            metricsOut.add(new WorkerChunkMetrics(
                    result.workerEndpoint(),
                    result.workerNodeId(),
                    result.sortedRows().length,
                    result.workerSortNanos(),
                    result.roundTripNanos()
            ));
        }

        return sortService.mergeSortedRowChunks(sortedChunks);
    }
}
