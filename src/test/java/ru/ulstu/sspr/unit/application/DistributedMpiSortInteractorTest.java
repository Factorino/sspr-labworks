package ru.ulstu.sspr.unit.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.MpiSortRequest;
import ru.ulstu.sspr.application.dto.MpiSortResponse;
import ru.ulstu.sspr.application.interactor.DistributedMpiSortInteractor;
import ru.ulstu.sspr.application.port.MpiCommunicatorPort;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DistributedMpiSortInteractorTest {
    @Test
    void exchangesDataAcrossTwoRanksSortsInParallelAndMatchesSequentialBaseline()
            throws ExecutionException, InterruptedException {
        InMemoryMpiCluster cluster = new InMemoryMpiCluster("ct120-arch", "ct121-fedora");
        MatrixGenerationSpec spec = new MatrixGenerationSpec(1_201, 12, -500.0, 500.0, true, 2026L);
        MpiSortRequest request = new MpiSortRequest(spec, true);

        List<String> rank0Logs = Collections.synchronizedList(new ArrayList<>());
        List<String> rank1Logs = Collections.synchronizedList(new ArrayList<>());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<MpiSortResponse> f0 = executor.submit(() -> createInteractor(cluster.endpoint(0))
                    .execute(request, rank0Logs::add));
            Future<MpiSortResponse> f1 = executor.submit(() -> createInteractor(cluster.endpoint(1))
                    .execute(request, rank1Logs::add));

            MpiSortResponse r0 = f0.get();
            MpiSortResponse r1 = f1.get();

            assertTrue(r0.isCoordinator());
            assertTrue(r0.sortedValid());
            assertTrue(r0.matchesSequential());
            assertEquals("ct120-arch", r0.nodeInfo().localNode());
            assertEquals("ct121-fedora", r0.nodeInfo().peerNode());
            assertEquals(600, r0.nodeInfo().rowsProcessedLocally());

            assertEquals("ct121-fedora", r1.nodeInfo().localNode());
            assertEquals("ct120-arch", r1.nodeInfo().peerNode());
            assertEquals(601, r1.nodeInfo().rowsProcessedLocally());
            assertTrue(r1.sortedValid());

            assertTrue(rank0Logs.stream().anyMatch(m -> m.contains("Соединение установлено") && m.contains("ct121-fedora")));
            assertTrue(rank1Logs.stream().anyMatch(m -> m.contains("Соединение установлено") && m.contains("ct120-arch")));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejectsWorldSizeOtherThanTwo() {
        MpiCommunicatorPort singleRank = new SingleRankStub();
        DistributedMpiSortInteractor interactor = createInteractor(singleRank);
        MpiSortRequest request = new MpiSortRequest(
                new MatrixGenerationSpec(10, 4, -5, 5, false, 1L),
                false
        );

        assertThrows(IllegalArgumentException.class, () -> interactor.execute(request));
    }

    private static DistributedMpiSortInteractor createInteractor(MpiCommunicatorPort comm) {
        return new DistributedMpiSortInteractor(
                new MatrixGenerator(),
                new MatrixRowSortService(),
                new SystemExecutionTimer(),
                comm
        );
    }

    private static final class InMemoryMpiCluster {
        private final CyclicBarrier barrier = new CyclicBarrier(2);
        private final Map<ChannelKey, BlockingQueue<Object>> channels = new ConcurrentHashMap<>();
        private final String[] nodeNames;

        private InMemoryMpiCluster(String rank0Node, String rank1Node) {
            this.nodeNames = new String[]{rank0Node, rank1Node};
        }

        private MpiCommunicatorPort endpoint(int rank) {
            return new MpiCommunicatorPort() {
                @Override
                public int rank() {
                    return rank;
                }

                @Override
                public int size() {
                    return 2;
                }

                @Override
                public String processorName() {
                    return nodeNames[rank];
                }

                @Override
                public void barrier() {
                    try {
                        barrier.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    } catch (BrokenBarrierException e) {
                        throw new IllegalStateException(e);
                    }
                }

                @Override
                public void sendInts(int[] data, int offset, int count, int destination, int tag) {
                    int[] slice = new int[count];
                    System.arraycopy(data, offset, slice, 0, count);
                    queueFor(rank, destination, tag).add(slice);
                }

                @Override
                public void receiveInts(int[] buffer, int offset, int count, int source, int tag) {
                    int[] received = (int[]) take(source, rank, tag);
                    System.arraycopy(received, 0, buffer, offset, count);
                }

                @Override
                public void sendDoubles(double[] data, int offset, int count, int destination, int tag) {
                    double[] slice = new double[count];
                    System.arraycopy(data, offset, slice, 0, count);
                    queueFor(rank, destination, tag).add(slice);
                }

                @Override
                public void receiveDoubles(double[] buffer, int offset, int count, int source, int tag) {
                    double[] received = (double[]) take(source, rank, tag);
                    System.arraycopy(received, 0, buffer, offset, count);
                }
            };
        }

        private BlockingQueue<Object> queueFor(int source, int destination, int tag) {
            return channels.computeIfAbsent(new ChannelKey(source, destination, tag), k -> new LinkedBlockingQueue<>());
        }

        private Object take(int source, int destination, int tag) {
            try {
                return queueFor(source, destination, tag).take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }

        private record ChannelKey(int source, int destination, int tag) {
        }
    }

    private static final class SingleRankStub implements MpiCommunicatorPort {
        @Override
        public int rank() {
            return 0;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public String processorName() {
            return "single";
        }

        @Override
        public void barrier() {
            // No-op for single-rank stub.
        }

        @Override
        public void sendInts(int[] data, int offset, int count, int destination, int tag) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void receiveInts(int[] buffer, int offset, int count, int source, int tag) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void sendDoubles(double[] data, int offset, int count, int destination, int tag) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void receiveDoubles(double[] buffer, int offset, int count, int source, int tag) {
            throw new UnsupportedOperationException();
        }
    }
}
