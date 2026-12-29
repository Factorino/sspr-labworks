package ru.ulstu.sspr.infrastructure.parallel;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.apache.ignite.Ignite;
import org.apache.ignite.IgniteCompute;
import org.apache.ignite.compute.ComputeJob;
import org.apache.ignite.compute.ComputeJobAdapter;
import org.apache.ignite.compute.ComputeJobResult;
import org.apache.ignite.compute.ComputeTaskSplitAdapter;
import org.apache.ignite.resources.IgniteInstanceResource;

import ru.ulstu.sspr.application.dto.GridChunkResult;
import ru.ulstu.sspr.application.port.DistributedGridComputePort;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * GridGain / Apache Ignite MapReduce adapter executing Variant 20 chunk sorting
 * across cluster server nodes via {@link ComputeTaskSplitAdapter}.
 */
public final class IgniteGridComputeAdapter implements DistributedGridComputePort, Closeable {
    private static final String ERR_NULL_IGNITE = "ignite must not be null";
    private static final String ERR_NULL_CHUNKS = "chunks must not be null";

    private final Ignite ignite;

    public IgniteGridComputeAdapter(Ignite ignite) {
        this.ignite = Objects.requireNonNull(ignite, ERR_NULL_IGNITE);
    }

    @Override
    public void close() {
        ignite.close();
    }

    @Override
    public int serverNodeCount() {
        return ignite.cluster().forServers().nodes().size();
    }

    @Override
    public List<GridChunkResult> executeChunkSorts(List<double[][]> chunks) {
        Objects.requireNonNull(chunks, ERR_NULL_CHUNKS);
        IgniteCompute compute = ignite.compute(ignite.cluster().forServers());
        return compute.execute(new MatrixChunkSortTask(), chunks);
    }

    private static final class MatrixChunkSortTask
            extends ComputeTaskSplitAdapter<List<double[][]>, List<GridChunkResult>> {
        private static final long serialVersionUID = 1L;

        @Override
        protected Collection<? extends ComputeJob> split(int gridSize, List<double[][]> chunks) {
            List<ComputeJob> jobs = new ArrayList<>(chunks.size());
            for (int i = 0; i < chunks.size(); i++) {
                jobs.add(new SortChunkComputeJob(i, chunks.get(i)));
            }
            return jobs;
        }

        @Override
        public List<GridChunkResult> reduce(List<ComputeJobResult> results) {
            List<GridChunkResult> reduced = new ArrayList<>(results.size());
            for (ComputeJobResult jobResult : results) {
                reduced.add(jobResult.getData());
            }
            reduced.sort(Comparator.comparingInt(GridChunkResult::partitionIndex));
            return reduced;
        }
    }

    private static final class SortChunkComputeJob extends ComputeJobAdapter {
        private static final long serialVersionUID = 1L;

        private final int partitionIndex;
        private final double[][] chunkRows;

        @IgniteInstanceResource
        private transient Ignite localIgnite;

        private SortChunkComputeJob(int partitionIndex, double[][] chunkRows) {
            this.partitionIndex = partitionIndex;
            this.chunkRows = chunkRows;
        }

        @Override
        public Object execute() {
            MatrixRowSortService sortService = new MatrixRowSortService();
            long startNanos = System.nanoTime();
            sortService.sortRowsInPlace(chunkRows);
            long elapsedNanos = Math.max(0L, System.nanoTime() - startNanos);

            String nodeId = localIgnite != null
                    ? String.valueOf(localIgnite.cluster().localNode().consistentId())
                    : "ignite-node";
            return new GridChunkResult(partitionIndex, nodeId, chunkRows, elapsedNanos);
        }
    }
}
