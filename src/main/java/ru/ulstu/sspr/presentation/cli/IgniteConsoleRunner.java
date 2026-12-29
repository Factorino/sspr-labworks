package ru.ulstu.sspr.presentation.cli;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.GridMatrixShapeDto;
import ru.ulstu.sspr.application.dto.GridNodeMetrics;
import ru.ulstu.sspr.application.dto.GridTimingDto;
import ru.ulstu.sspr.application.dto.IgniteBenchmarkRequest;
import ru.ulstu.sspr.application.dto.IgniteBenchmarkResponse;
import ru.ulstu.sspr.application.interactor.IgniteDistributedSortInteractor;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Console presentation runner for Lab 2.6 displaying Apache Ignite cluster
 * topology, per-node job timings, and verification results.
 */
public final class IgniteConsoleRunner {
    private static final String HEADER =
            "=== ССПР ЛР 2.6: Распределённые вычисления на Apache Ignite / GridGain (вариант 20) ===";
    private static final String DIVIDER =
            "--------------------------------------------------------------------------------";
    private static final String MATRIX_LINE_FORMAT =
            "Матрица: %dx%d (%s) | Серверных узлов в кластере: %d | Партиций: %d%n";
    private static final String GENERATION_LINE_FORMAT =
            "Генерация матрицы:                       %s%n";
    private static final String DISTRIBUTED_LINE_FORMAT =
            "Распределённое выполнение Apache Ignite: %s%n";
    private static final String BASELINE_LINE_FORMAT =
            "Однопоточный эталон:                     %s%n";
    private static final String NODE_HEADER_FORMAT = "%-28s | %-12s | %s%n";
    private static final String NODE_ROW_FORMAT = "%-28s | %-12d | %s%n";
    private static final String VERIFICATION_LINE_FORMAT =
            "Корректность сортировки: %s | Совпадение с эталоном: %s%n";

    private static final String COL_NODE = "Узел Ignite";
    private static final String COL_ROWS = "Строк";
    private static final String COL_TIME = "Локальная сортировка";
    private static final String TYPE_DOUBLE = "double";
    private static final String TYPE_INT = "int";
    private static final String YES = "ДА";
    private static final String NO = "НЕТ";

    private static final String USAGE_TEXT = """
            Usage: java [ignite-jvm-opens] -cp target/classes:target/dependency/* ru.ulstu.sspr.main.Application [options]
              --mode <server|client|embedded>  Node role (default: embedded)
              --node-name <name>               Consistent Ignite node name
              --addresses <a1,a2>              Comma-separated TCP discovery addresses
              --size <N>                       Square matrix size N x N (default: 2000)
              --rows <R> / --cols <C>          Explicit matrix dimensions
              --fractional                     Generate fractional double values
              --partitions <P>                 Compute job count (default: server node count)
              --seed <S>                       Deterministic RNG seed (default: 2026)
              --no-baseline                    Skip sequential baseline check
              --help, -h                       Print this help message""";

    private static final String ERR_NULL_INTERACTOR = "interactor must not be null";
    private static final String ERR_NULL_OUT = "out must not be null";

    private final IgniteDistributedSortInteractor interactor;

    public IgniteConsoleRunner(IgniteDistributedSortInteractor interactor) {
        this.interactor = Objects.requireNonNull(interactor, ERR_NULL_INTERACTOR);
    }

    public static void printUsage(PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);
        out.println(USAGE_TEXT);
    }

    private static void printReport(
            IgniteBenchmarkRequest request,
            IgniteBenchmarkResponse response,
            PrintStream out
    ) {
        GridMatrixShapeDto shape = response.matrix();
        GridTimingDto timing = response.timing();
        String typeLabel = shape.fractional() ? TYPE_DOUBLE : TYPE_INT;

        out.println(DIVIDER);
        out.println(HEADER);
        out.printf(
                Locale.ROOT,
                MATRIX_LINE_FORMAT,
                shape.rows(),
                shape.cols(),
                typeLabel,
                response.serverNodeCount(),
                response.nodeMetrics().size()
        );
        out.printf(Locale.ROOT, GENERATION_LINE_FORMAT, MatrixTextFormatter.formatDuration(timing.generationNanos()));
        out.printf(Locale.ROOT, DISTRIBUTED_LINE_FORMAT, MatrixTextFormatter.formatDuration(timing.distributedNanos()));
        if (request.compareSequential()) {
            out.printf(
                    Locale.ROOT,
                    BASELINE_LINE_FORMAT,
                    MatrixTextFormatter.formatDuration(timing.sequentialBaselineNanos())
            );
        }
        out.println(DIVIDER);
        out.printf(Locale.ROOT, NODE_HEADER_FORMAT, COL_NODE, COL_ROWS, COL_TIME);
        out.println(DIVIDER);
        for (GridNodeMetrics node : response.nodeMetrics()) {
            out.printf(
                    Locale.ROOT,
                    NODE_ROW_FORMAT,
                    node.nodeId(),
                    node.rowsSorted(),
                    MatrixTextFormatter.formatDuration(node.nodeSortNanos())
            );
        }
        out.println(DIVIDER);
        out.printf(
                Locale.ROOT,
                VERIFICATION_LINE_FORMAT,
                response.sortedValid() ? YES : NO,
                response.matchesSequential() ? YES : NO
        );
        out.println(DIVIDER);
    }

    public IgniteBenchmarkResponse run(IgniteBenchmarkRequest request, PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);

        IgniteBenchmarkResponse response = interactor.execute(request);
        printReport(request, response, out);
        return response;
    }
}
