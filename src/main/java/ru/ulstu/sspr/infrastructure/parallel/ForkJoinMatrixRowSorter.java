package ru.ulstu.sspr.infrastructure.parallel;

import java.io.Closeable;
import java.util.Objects;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Parallel Variant 20 row sorter implemented with {@link ForkJoinPool}
 * and divide-and-conquer {@link RecursiveAction} merge sort.
 */
public final class ForkJoinMatrixRowSorter implements MatrixRowSortPort, Closeable {
    public static final String ALGORITHM_NAME = "ForkJoinPool";

    private static final int MIN_SEQUENTIAL_THRESHOLD = 256;
    private static final int TASKS_PER_THREAD_FACTOR = 4;

    private static final String ERR_NULL_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_MATRIX = "matrix must not be null";
    private static final String ERR_NON_POSITIVE_PARALLELISM = "parallelism must be positive";

    private final MatrixRowSortService sortService;
    private final int parallelism;
    private final ForkJoinPool forkJoinPool;

    public ForkJoinMatrixRowSorter(MatrixRowSortService sortService, int parallelism) {
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SERVICE);
        if (parallelism <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_PARALLELISM);
        }
        this.parallelism = parallelism;
        this.forkJoinPool = new ForkJoinPool(parallelism);
    }

    @Override
    public void close() {
        forkJoinPool.shutdownNow();
    }

    private static int[] buildIdentityOrder(int rows) {
        int[] order = new int[rows];
        for (int i = 0; i < rows; i++) {
            order[i] = i;
        }
        return order;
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
        if (parallelism == 1 || rows < MIN_SEQUENTIAL_THRESHOLD) {
            return sortService.sortRowsByFirstElement(matrix);
        }

        double[] firstElements = matrix.firstColumn();
        int[] order = buildIdentityOrder(rows);
        int[] buffer = new int[rows];
        int threshold = Math.max(MIN_SEQUENTIAL_THRESHOLD, rows / (parallelism * TASKS_PER_THREAD_FACTOR));

        SortContext context = new SortContext(sortService, firstElements, order, buffer, threshold);
        forkJoinPool.invoke(new SortOrderTask(context, 0, rows));

        return matrix.reorderRows(order);
    }

    private record SortContext(
            MatrixRowSortService sortService,
            double[] firstElements,
            int[] order,
            int[] buffer,
            int threshold
    ) {
    }

    private static final class SortOrderTask extends RecursiveAction {
        private static final long serialVersionUID = 1L;

        private final transient SortContext context;
        private final int fromInclusive;
        private final int toExclusive;

        private SortOrderTask(SortContext context, int fromInclusive, int toExclusive) {
            this.context = context;
            this.fromInclusive = fromInclusive;
            this.toExclusive = toExclusive;
        }

        @Override
        protected void compute() {
            int length = toExclusive - fromInclusive;
            if (length <= context.threshold()) {
                context.sortService().sortRowOrderRange(
                        context.firstElements(),
                        context.order(),
                        context.buffer(),
                        fromInclusive,
                        toExclusive
                );
                return;
            }

            int mid = fromInclusive + (length >>> 1);
            SortOrderTask left = new SortOrderTask(context, fromInclusive, mid);
            SortOrderTask right = new SortOrderTask(context, mid, toExclusive);
            invokeAll(left, right);

            context.sortService().mergeSortedRowOrders(
                    context.firstElements(),
                    context.order(),
                    context.buffer(),
                    fromInclusive,
                    mid,
                    toExclusive
            );
        }
    }
}
