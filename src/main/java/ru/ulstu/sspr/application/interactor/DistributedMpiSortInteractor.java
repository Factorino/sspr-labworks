package ru.ulstu.sspr.application.interactor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.MpiNodeInfo;
import ru.ulstu.sspr.application.dto.MpiSortRequest;
import ru.ulstu.sspr.application.dto.MpiSortResponse;
import ru.ulstu.sspr.application.dto.MpiTimingMetrics;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MpiCommunicatorPort;
import ru.ulstu.sspr.application.port.MpiStatusListener;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Two-process distributed Variant 20 row-sorting interactor communicating over
 * {@link MpiCommunicatorPort}: Rank 0 generates and splits the matrix, both ranks
 * sort their halves in parallel, and Rank 0 merges and validates the final result.
 */
public final class DistributedMpiSortInteractor implements Interactor<MpiSortRequest, MpiSortResponse> {
    private static final int REQUIRED_WORLD_SIZE = 2;
    private static final int RANK_COORDINATOR = 0;
    private static final int RANK_WORKER = 1;
    private static final int METADATA_LENGTH = 2;
    private static final int MAX_DOUBLES_PER_MESSAGE = 1_000_000;

    private static final int TAG_HANDSHAKE_LEN = 10;
    private static final int TAG_HANDSHAKE_NAME = 11;
    private static final int TAG_METADATA = 20;
    private static final int TAG_TO_WORKER = 21;
    private static final int TAG_FROM_WORKER = 22;

    private static final String LABEL_GENERATE = "mpi-generate";
    private static final String LABEL_LOCAL_SORT = "mpi-local-sort";
    private static final String LABEL_MPI_TOTAL = "mpi-distributed-sort";
    private static final String LABEL_SEQUENTIAL = "sequential-baseline";

    private static final String MSG_INITIALIZED_FORMAT =
            "[Rank %d/%d @ %s] MPI-экземпляр запущен, ожидание подключения партнёра...";
    private static final String MSG_CONNECTED_FORMAT =
            "[Rank %d/%d @ %s] Соединение установлено с Rank %d (%s), барьер пройден.";
    private static final String MSG_COORDINATOR_SEND_FORMAT =
            "[Rank 0 @ %s] Отправка %d строк (%dx%d) на Rank 1 (%s)...";
    private static final String MSG_COORDINATOR_LOCAL_FORMAT =
            "[Rank 0 @ %s] Параллельная локальная сортировка первых %d строк...";
    private static final String MSG_COORDINATOR_RECV_FORMAT =
            "[Rank 0 @ %s] Ожидание и приём %d отсортированных строк от Rank 1 (%s)...";
    private static final String MSG_COORDINATOR_MERGE_FORMAT =
            "[Rank 0 @ %s] Получено %d строк от Rank 1, выполняется слияние отсортированных половин...";
    private static final String MSG_WORKER_RECV_FORMAT =
            "[Rank 1 @ %s] Приём %d строк (%dx%d) от Rank 0 (%s)...";
    private static final String MSG_WORKER_SORT_FORMAT =
            "[Rank 1 @ %s] Выполнение локальной сортировки %d строк...";
    private static final String MSG_WORKER_SEND_FORMAT =
            "[Rank 1 @ %s] Отправка %d отсортированных строк обратно на Rank 0 (%s)...";
    private static final String MSG_DONE_FORMAT =
            "[Rank %d/%d @ %s] Обмен данными завершён, итоговый барьер пройден.";

    private static final String ERR_NULL_GENERATOR = "matrixGenerator must not be null";
    private static final String ERR_NULL_SORT_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_NULL_COMM = "communicator must not be null";
    private static final String ERR_NULL_REQUEST = "request must not be null";
    private static final String ERR_INVALID_WORLD_SIZE_FORMAT =
            "Lab 2.4 requires exactly %d MPI processes (Rank 0 and Rank 1), got: %d";

    private final MatrixGenerator matrixGenerator;
    private final MatrixRowSortService sortService;
    private final ExecutionTimerPort executionTimer;
    private final MpiCommunicatorPort communicator;

    public DistributedMpiSortInteractor(
            MatrixGenerator matrixGenerator,
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer,
            MpiCommunicatorPort communicator
    ) {
        this.matrixGenerator = Objects.requireNonNull(matrixGenerator, ERR_NULL_GENERATOR);
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SORT_SERVICE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
        this.communicator = Objects.requireNonNull(communicator, ERR_NULL_COMM);
    }

    private static double[] flattenRows(double[][] rows, int cols) {
        double[] flat = new double[rows.length * cols];
        for (int i = 0; i < rows.length; i++) {
            System.arraycopy(rows[i], 0, flat, i * cols, cols);
        }
        return flat;
    }

    private static double[][] unflattenRows(double[] flat, int rowCount, int cols) {
        double[][] rows = new double[rowCount][cols];
        for (int i = 0; i < rowCount; i++) {
            System.arraycopy(flat, i * cols, rows[i], 0, cols);
        }
        return rows;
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

    private static String decodeNodeName(int[] codes) {
        byte[] bytes = new byte[codes.length];
        for (int i = 0; i < codes.length; i++) {
            bytes[i] = (byte) codes[i];
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void emit(MpiStatusListener listener, String message) {
        if (listener != null) {
            listener.onStatus(message);
        }
    }

    @Override
    public MpiSortResponse execute(MpiSortRequest request) {
        return execute(request, null);
    }

    public MpiSortResponse execute(MpiSortRequest request, MpiStatusListener statusListener) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        int worldSize = communicator.size();
        if (worldSize != REQUIRED_WORLD_SIZE) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_WORLD_SIZE_FORMAT, REQUIRED_WORLD_SIZE, worldSize)
            );
        }

        int rank = communicator.rank();
        String localNode = communicator.processorName();
        emit(statusListener, String.format(Locale.ROOT, MSG_INITIALIZED_FORMAT, rank, worldSize, localNode));

        String peerNode = exchangePeerName(rank, localNode);
        int peerRank = rank == RANK_COORDINATOR ? RANK_WORKER : RANK_COORDINATOR;
        communicator.barrier();
        emit(
                statusListener,
                String.format(Locale.ROOT, MSG_CONNECTED_FORMAT, rank, worldSize, localNode, peerRank, peerNode)
        );

        MpiSortResponse response = rank == RANK_COORDINATOR
                ? runCoordinator(request, localNode, peerNode, statusListener)
                : runWorker(localNode, peerNode, statusListener);

        communicator.barrier();
        emit(statusListener, String.format(Locale.ROOT, MSG_DONE_FORMAT, rank, worldSize, localNode));
        return response;
    }

    private String exchangePeerName(int rank, String localNode) {
        byte[] localBytes = localNode.getBytes(StandardCharsets.UTF_8);
        int[] localCodes = new int[localBytes.length];
        for (int i = 0; i < localBytes.length; i++) {
            localCodes[i] = localBytes[i] & 0xFF;
        }
        int[] sendLen = {localCodes.length};
        int[] recvLen = new int[1];

        if (rank == RANK_COORDINATOR) {
            communicator.sendInts(sendLen, 0, 1, RANK_WORKER, TAG_HANDSHAKE_LEN);
            communicator.sendInts(localCodes, 0, localCodes.length, RANK_WORKER, TAG_HANDSHAKE_NAME);
            communicator.receiveInts(recvLen, 0, 1, RANK_WORKER, TAG_HANDSHAKE_LEN);
            int[] peerCodes = new int[recvLen[0]];
            communicator.receiveInts(peerCodes, 0, peerCodes.length, RANK_WORKER, TAG_HANDSHAKE_NAME);
            return decodeNodeName(peerCodes);
        }

        communicator.receiveInts(recvLen, 0, 1, RANK_COORDINATOR, TAG_HANDSHAKE_LEN);
        int[] peerCodes = new int[recvLen[0]];
        communicator.receiveInts(peerCodes, 0, peerCodes.length, RANK_COORDINATOR, TAG_HANDSHAKE_NAME);
        communicator.sendInts(sendLen, 0, 1, RANK_COORDINATOR, TAG_HANDSHAKE_LEN);
        communicator.sendInts(localCodes, 0, localCodes.length, RANK_COORDINATOR, TAG_HANDSHAKE_NAME);
        return decodeNodeName(peerCodes);
    }

    private MpiSortResponse runCoordinator(
            MpiSortRequest request,
            String localNode,
            String peerNode,
            MpiStatusListener statusListener
    ) {
        TimedResult<Matrix> generated = executionTimer.measure(
                LABEL_GENERATE,
                () -> matrixGenerator.generate(request.spec())
        );
        Matrix matrix = generated.value();
        double[][] allRows = matrix.toDoubleArray();
        int totalRows = matrix.rows();
        int cols = matrix.cols();
        int leftRowCount = totalRows / 2;
        int rightRowCount = totalRows - leftRowCount;

        double[][] leftRows = Arrays.copyOfRange(allRows, 0, leftRowCount);
        double[][] rightRows = Arrays.copyOfRange(allRows, leftRowCount, totalRows);
        long[] localSortHolder = new long[1];

        TimedResult<double[][]> distributedResult = executionTimer.measure(LABEL_MPI_TOTAL, () -> {
            int[] meta = {rightRowCount, cols};
            communicator.sendInts(meta, 0, METADATA_LENGTH, RANK_WORKER, TAG_METADATA);

            emit(
                    statusListener,
                    String.format(Locale.ROOT, MSG_COORDINATOR_SEND_FORMAT, localNode, rightRowCount, rightRowCount, cols, peerNode)
            );
            sendDoubleBufferChunked(flattenRows(rightRows, cols), RANK_WORKER, TAG_TO_WORKER);

            emit(statusListener, String.format(Locale.ROOT, MSG_COORDINATOR_LOCAL_FORMAT, localNode, leftRowCount));
            TimedResult<Void> localTimed = executionTimer.measure(
                    LABEL_LOCAL_SORT,
                    () -> sortService.sortRowsInPlace(leftRows)
            );
            localSortHolder[0] = localTimed.elapsedNanos();

            emit(statusListener, String.format(Locale.ROOT, MSG_COORDINATOR_RECV_FORMAT, localNode, rightRowCount, peerNode));
            double[] sortedRightFlat = receiveDoubleBufferChunked(rightRowCount * cols, RANK_WORKER, TAG_FROM_WORKER);
            double[][] sortedRightRows = unflattenRows(sortedRightFlat, rightRowCount, cols);

            emit(statusListener, String.format(Locale.ROOT, MSG_COORDINATOR_MERGE_FORMAT, localNode, rightRowCount));
            return sortService.mergeSortedRowChunks(List.of(leftRows, sortedRightRows));
        });

        double[][] merged = distributedResult.value();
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

        MpiNodeInfo nodeInfo = new MpiNodeInfo(
                RANK_COORDINATOR,
                REQUIRED_WORLD_SIZE,
                localNode,
                peerNode,
                leftRowCount
        );
        MpiTimingMetrics timing = new MpiTimingMetrics(
                generated.elapsedNanos(),
                localSortHolder[0],
                distributedResult.elapsedNanos(),
                baselineNanos
        );
        return new MpiSortResponse(nodeInfo, timing, sortedValid, matchesSequential);
    }

    private MpiSortResponse runWorker(
            String localNode,
            String peerNode,
            MpiStatusListener statusListener
    ) {
        int[] meta = new int[METADATA_LENGTH];
        communicator.receiveInts(meta, 0, METADATA_LENGTH, RANK_COORDINATOR, TAG_METADATA);
        int workerRows = meta[0];
        int cols = meta[1];

        long[] localSortHolder = new long[1];
        TimedResult<Boolean> workerTotal = executionTimer.measure(LABEL_MPI_TOTAL, () -> {
            emit(
                    statusListener,
                    String.format(Locale.ROOT, MSG_WORKER_RECV_FORMAT, localNode, workerRows, workerRows, cols, peerNode)
            );
            double[] flat = receiveDoubleBufferChunked(workerRows * cols, RANK_COORDINATOR, TAG_TO_WORKER);
            double[][] rows = unflattenRows(flat, workerRows, cols);

            emit(statusListener, String.format(Locale.ROOT, MSG_WORKER_SORT_FORMAT, localNode, workerRows));
            TimedResult<Void> localTimed = executionTimer.measure(
                    LABEL_LOCAL_SORT,
                    () -> sortService.sortRowsInPlace(rows)
            );
            localSortHolder[0] = localTimed.elapsedNanos();

            emit(statusListener, String.format(Locale.ROOT, MSG_WORKER_SEND_FORMAT, localNode, workerRows, peerNode));
            sendDoubleBufferChunked(flattenRows(rows, cols), RANK_COORDINATOR, TAG_FROM_WORKER);
            return sortService.isSortedByFirstElement(rows);
        });

        MpiNodeInfo nodeInfo = new MpiNodeInfo(
                RANK_WORKER,
                REQUIRED_WORLD_SIZE,
                localNode,
                peerNode,
                workerRows
        );
        MpiTimingMetrics timing = new MpiTimingMetrics(
                0L,
                localSortHolder[0],
                workerTotal.elapsedNanos(),
                0L
        );
        return new MpiSortResponse(nodeInfo, timing, workerTotal.value(), true);
    }

    private void sendDoubleBufferChunked(double[] data, int destination, int baseTag) {
        int offset = 0;
        int chunkTag = baseTag;
        while (offset < data.length) {
            int count = Math.min(MAX_DOUBLES_PER_MESSAGE, data.length - offset);
            communicator.sendDoubles(data, offset, count, destination, chunkTag);
            offset += count;
            chunkTag++;
        }
    }

    private double[] receiveDoubleBufferChunked(int totalElements, int source, int baseTag) {
        double[] buffer = new double[totalElements];
        int offset = 0;
        int chunkTag = baseTag;
        while (offset < totalElements) {
            int count = Math.min(MAX_DOUBLES_PER_MESSAGE, totalElements - offset);
            communicator.receiveDoubles(buffer, offset, count, source, chunkTag);
            offset += count;
            chunkTag++;
        }
        return buffer;
    }
}
