package ru.ulstu.sspr.integration;

import java.util.List;

import org.apache.ignite.Ignite;
import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.IgniteBenchmarkRequest;
import ru.ulstu.sspr.application.dto.IgniteBenchmarkResponse;
import ru.ulstu.sspr.application.interactor.IgniteDistributedSortInteractor;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.IgniteGridComputeAdapter;
import ru.ulstu.sspr.infrastructure.parallel.IgniteNodeFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IgniteDistributedGridIntegrationTest {
    private static final List<String> LOOPBACK_ADDRESSES = List.of("127.0.0.1:47500..47509");

    @Test
    void executesVariant20MapReduceAcrossTwoIgniteServerNodesAndMatchesBaseline() {
        try (Ignite server1 = IgniteNodeFactory.startNode("test-server-1", false, LOOPBACK_ADDRESSES);
             Ignite server2 = IgniteNodeFactory.startNode("test-server-2", false, LOOPBACK_ADDRESSES);
             IgniteGridComputeAdapter computeAdapter = new IgniteGridComputeAdapter(
                     IgniteNodeFactory.startNode("test-client", true, LOOPBACK_ADDRESSES)
             )) {
            assertEquals(2, server1.cluster().forServers().nodes().size());
            assertEquals(2, server2.cluster().forServers().nodes().size());

            IgniteDistributedSortInteractor interactor = new IgniteDistributedSortInteractor(
                    new MatrixGenerator(),
                    new MatrixRowSortService(),
                    new SystemExecutionTimer(),
                    computeAdapter
            );

            IgniteBenchmarkRequest request = new IgniteBenchmarkRequest(
                    MatrixGenerationSpec.square(1_004, -500, 500, false, 2026L),
                    2,
                    true
            );

            IgniteBenchmarkResponse response = interactor.execute(request);

            assertEquals(2, response.serverNodeCount());
            assertEquals(1_004, response.matrix().rows());
            assertEquals(1_004, response.matrix().cols());
            assertEquals(2, response.nodeMetrics().size());
            assertTrue(response.sortedValid());
            assertTrue(response.matchesSequential());
            assertTrue(response.timing().distributedNanos() > 0L);
        }
    }
}
