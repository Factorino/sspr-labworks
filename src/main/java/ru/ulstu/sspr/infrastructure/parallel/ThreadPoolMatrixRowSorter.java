package ru.ulstu.sspr.infrastructure.parallel;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Parallel Variant 20 row sorter implemented with {@link ThreadPoolExecutor}
 * and {@link LinkedBlockingQueue}: sorts disjoint row slices concurrently and
 * merges sorted runs in parallel pairwise rounds.
 */
public final class ThreadPoolMatrixRowSorter implements MatrixRowSortPort, Closeable {
    public static final String ALGORITHM_NAME = "ThreadPoolExecutor";

    private static final int MIN_PARALLEL_ROWS = 256;
    private static final long KEEP_ALIVE_MS = 0L;
    private static final String THREAD_NAME_PREFIX = "matrix-pool-worker-";

    private static final String ERR_NULL_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NON_POSITIVE_THREADS = "threads must be positive";
    private static final String ERR_INTERRUPTED = "Parallel row sorting was interrupted";
    private static final String ERR_EXECUTION_FAILED = "Parallel row sorting failed";

    private final MatrixRowSortService sortService;
    private final int threads;
    private final ThreadPoolExecutor executor;

    public ThreadPoolMatrixRowSorter(MatrixRowSortService sortService, int threads) {
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SERVICE);
        if (threads <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_THREADS);
        }
        this.threads = threads;
        this.executor = createExecutor(threads);
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    private static ThreadPoolExecutor createExecutor(int threads) {
        AtomicInteger counter = new AtomicInteger(1);
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, THREAD_NAME_PREFIX + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };

        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                threads,
                threads,
                KEEP_ALIVE_MS,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                factory
        );
        pool.prestartAllCoreThreads();
        return pool;
    }

    private static int[] buildIdentityOrder(int rows) {
        int[] order = new int[rows];
        for (int i = 0; i < rows; i++) {
            order[i] = i;
        }
        return order;
    }

    private static List<Range> partitionRanges(int totalRows, int parts) {
        List<Range> ranges = new ArrayList<>(parts);
        int baseSize = totalRows / parts;
        int remainder = totalRows % parts;
        int start = 0;

        for (int i = 0; i < parts; i++) {
            int size = baseSize + (i < remainder ? 1 : 0);
            if (size > 0) {
                ranges.add(new Range(start, start + size));
                start += size;
            }
        }
        return ranges;
    }

    private static void awaitAll(List<Future<?>> futures) {
        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(ERR_INTERRUPTED, e);
            } catch (ExecutionException e) {
                throw new IllegalStateException(ERR_EXECUTION_FAILED, e.getCause());
            }
        }
    }

    @Override
    public String algorithmName() {
        return ALGORITHM_NAME;
    }

    @Override
    public Matrix sortRows(Matrix matrix) {
        if (matrix == null) {
            throw new IllegalArgumentException(ERR_NULL_MATRIX);
        }

        int rows = matrix.rows();
        if (rows <= 1) {
            return matrix;
        }
        if (threads == 1 || rows < MIN_PARALLEL_ROWS) {
            return sortService.sortRowsByFirstElement(matrix);
        }

        double[] firstElements = matrix.firstColumn();
        int[] order = buildIdentityOrder(rows);
        int[] buffer = new int[rows];
        int chunkCount = Math.min(threads, rows);
        List<Range> ranges = partitionRanges(rows, chunkCount);

        sortRangesConcurrently(firstElements, order, buffer, ranges);
        mergeRangesConcurrently(firstElements, order, buffer, ranges);

        return matrix.reorderRows(order);
    }

    private void sortRangesConcurrently(
            double[] firstElements,
            int[] order,
            int[] buffer,
            List<Range> ranges
    ) {
        List<Future<?>> tasks = new ArrayList<>(ranges.size());
        for (Range range : ranges) {
            tasks.add(executor.submit(() -> sortService.sortRowOrderRange(
                    firstElements,
                    order,
                    buffer,
                    range.from(),
                    range.to()
            )));
        }
        awaitAll(tasks);
    }

    private void mergeRangesConcurrently(
            double[] firstElements,
            int[] order,
            int[] buffer,
            List<Range> initialRanges
    ) {
        List<Range> current = initialRanges;
        while (current.size() > 1) {
            List<Range> nextRound = new ArrayList<>((current.size() + 1) / 2);
            List<Future<?>> mergeTasks = new ArrayList<>(current.size() / 2);

            for (int i = 0; i < current.size(); i += 2) {
                if (i + 1 < current.size()) {
                    Range left = current.get(i);
                    Range right = current.get(i + 1);
                    nextRound.add(new Range(left.from(), right.to()));
                    mergeTasks.add(executor.submit(() -> sortService.mergeSortedRowOrders(
                            firstElements,
                            order,
                            buffer,
                            left.from(),
                            left.to(),
                            right.to()
                    )));
                } else {
                    nextRound.add(current.get(i));
                }
            }

            awaitAll(mergeTasks);
            current = nextRound;
        }
    }

    private record Range(int from, int to) {
    }
}
