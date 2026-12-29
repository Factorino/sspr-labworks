package ru.ulstu.sspr.application.interactor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.GridChunkResult;
import ru.ulstu.sspr.application.dto.GridMatrixShapeDto;
import ru.ulstu.sspr.application.dto.GridNodeMetrics;
import ru.ulstu.sspr.application.dto.GridTimingDto;
import ru.ulstu.sspr.application.dto.IgniteBenchmarkRequest;
import ru.ulstu.sspr.application.dto.IgniteBenchmarkResponse;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.DistributedGridComputePort;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Interactor executing distributed Variant 20 row sorting across an Apache Ignite
 * compute grid, merging reduced chunks, and measuring execution time.
 */
public final class IgniteDistributedSortInteractor
        implements Interactor<IgniteBenchmarkRequest, IgniteBenchmarkResponse> {
    private static final String LABEL_GENERATE = "ignite-generate";
    private static final String LABEL_DISTRIBUTED = "ignite-compute-sort";
    private static final String LABEL_SEQUENTIAL = "ignite-sequential-baseline";

    private static final String ERR_NULL_GENERATOR = "matrixGenerator must not be null";
    private static final String ERR_NULL_SORT_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_GRID = "gridComputePort must not be null";
    private static final String ERR_NULL_REQUEST = "request must not be null";
    private static final String ERR_NO_SERVER_NODES = "No Apache Ignite server nodes found in cluster";

    private final MatrixGenerator matrixGenerator;
    private final MatrixRowSortService sortService;
    private final ExecutionTimerPort executionTimer;
    private final DistributedGridComputePort gridComputePort;

    public IgniteDistributedSortInteractor(
            MatrixGenerator matrixGenerator,
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer,
            DistributedGridComputePort gridComputePort
    ) {
        this.matrixGenerator = Objects.requireNonNull(matrixGenerator, ERR_NULL_GENERATOR);
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SORT_SERVICE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
        this.gridComputePort = Objects.requireNonNull(gridComputePort, ERR_NULL_GRID);
    }

    private static List<double[][]> partitionRows(double[][] allRows, int requestedPartitions) {
        int parts = Math.clamp(requestedPartitions, 1, allRows.length);
        List<double[][]> chunks = new ArrayList<>(parts);
        int baseSize = allRows.length / parts;
        int remainder = allRows.length % parts;
        int offset = 0;

        for (int i = 0; i < parts; i++) {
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
    public IgniteBenchmarkResponse execute(IgniteBenchmarkRequest request) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        int serverNodes = gridComputePort.serverNodeCount();
        if (serverNodes <= 0) {
            throw new IllegalStateException(ERR_NO_SERVER_NODES);
        }

        MatrixGenerationSpec spec = request.spec();
        TimedResult<Matrix> generated = executionTimer.measure(
                LABEL_GENERATE,
                () -> matrixGenerator.generate(spec)
        );
        Matrix matrix = generated.value();
        int partitionCount = request.partitions() > 0 ? request.partitions() : serverNodes;
        List<double[][]> chunks = partitionRows(matrix.toDoubleArray(), partitionCount);

        List<GridNodeMetrics> metrics = new ArrayList<>(chunks.size());
        TimedResult<double[][]> distributedTimed = executionTimer.measure(
                LABEL_DISTRIBUTED,
                () -> runOnGridAndMerge(chunks, metrics)
        );

        double[][] merged = distributedTimed.value();
        boolean sortedValid = sortService.isSortedByFirstElement(merged);
        long baselineNanos = 0L;
        boolean matchesSequential = true;

        if (request.compareSequential()) {
            double[][] baselineCopy = matrix.toDoubleArray();
            TimedResult<Void> baselineTimed = executionTimer.measure(
                    LABEL_SEQUENTIAL,
                    () -> sortService.sortRowsInPlace(baselineCopy)
            );
            baselineNanos = baselineTimed.elapsedNanos();
            matchesSequential = rowsDeepEquals(baselineCopy, merged);
        }

        return new IgniteBenchmarkResponse(
                new GridMatrixShapeDto(spec.rows(), spec.cols(), spec.fractional()),
                new GridTimingDto(generated.elapsedNanos(), distributedTimed.elapsedNanos(), baselineNanos),
                serverNodes,
                sortedValid,
                matchesSequential,
                metrics
        );
    }

    private double[][] runOnGridAndMerge(List<double[][]> chunks, List<GridNodeMetrics> metricsOut) {
        List<GridChunkResult> results = gridComputePort.executeChunkSorts(chunks);
        List<double[][]> sortedChunks = new ArrayList<>(results.size());

        for (GridChunkResult chunkResult : results) {
            sortedChunks.add(chunkResult.sortedRows());
            metricsOut.add(new GridNodeMetrics(
                    chunkResult.nodeId(),
                    chunkResult.sortedRows().length,
                    chunkResult.nodeSortNanos()
            ));
        }
        return sortService.mergeSortedRowChunks(sortedChunks);
    }
}
