package ru.ulstu.sspr.presentation.cli;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.MpiNodeInfo;
import ru.ulstu.sspr.application.dto.MpiSortRequest;
import ru.ulstu.sspr.application.dto.MpiSortResponse;
import ru.ulstu.sspr.application.dto.MpiTimingMetrics;
import ru.ulstu.sspr.application.interactor.DistributedMpiSortInteractor;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Console presentation runner for Lab 2.4 printing live MPI connection status
 * messages and final timing/verification metrics.
 */
public final class MpiConsoleRunner {
    private static final String DIVIDER =
            "--------------------------------------------------------------------------------";
    private static final String COORDINATOR_HEADER =
            "=== ССПР ЛР 2.4: Параллельная сортировка матрицы на MPI (вариант 20) ===";
    private static final String COORDINATOR_SUMMARY_FORMAT =
            "Узел Rank 0 (%s) <-> Rank 1 (%s) | Матрица: %dx%d (%s, seed=%d)%n";
    private static final String TIMING_GENERATION_FORMAT =
            "Генерация матрицы на Rank 0:           %s%n";
    private static final String TIMING_LOCAL_FORMAT =
            "Локальная сортировка половины (%d строк): %s%n";
    private static final String TIMING_MPI_TOTAL_FORMAT =
            "Общее время параллельного MPI-алгоритма: %s%n";
    private static final String TIMING_SEQUENTIAL_FORMAT =
            "Время однопоточного эталона (Rank 0):    %s%n";
    private static final String VERIFICATION_FORMAT =
            "Корректность сортировки: %s | Совпадение с однопоточным эталоном: %s%n";
    private static final String WORKER_SUMMARY_FORMAT =
            "[Rank 1 @ %s] Итог воркера: обработано %d строк, локальная сортировка %s, всего %s, корректно=%s%n";

    private static final String TYPE_FRACTIONAL = "double";
    private static final String TYPE_INTEGER = "int";
    private static final String YES = "ДА";
    private static final String NO = "НЕТ";

    private static final String USAGE_TEXT =
            "Usage: mpjrun.sh -np 2 -dev niodev -machinesfile scripts/mpj/machines -cp target/classes "
                    + "ru.ulstu.sspr.main.Application [options]\n"
                    + "  --size <N>        Square matrix size N x N (default: 2000)\n"
                    + "  --rows <R>        Row count (default: 2000)\n"
                    + "  --cols <C>        Column count (default: 2000)\n"
                    + "  --min <V>         Minimum value (default: -10000)\n"
                    + "  --max <V>         Maximum value (default: 10000)\n"
                    + "  --fractional      Generate fractional double values\n"
                    + "  --seed <S>        Deterministic RNG seed (default: 2026)\n"
                    + "  --no-baseline     Skip sequential baseline comparison on Rank 0\n"
                    + "  --help, -h        Print this help message";

    private static final String ERR_NULL_INTERACTOR = "interactor must not be null";
    private static final String ERR_NULL_OUT = "out must not be null";

    private final DistributedMpiSortInteractor interactor;

    public MpiConsoleRunner(DistributedMpiSortInteractor interactor) {
        this.interactor = Objects.requireNonNull(interactor, ERR_NULL_INTERACTOR);
    }

    public static void printUsage(PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);
        out.println(USAGE_TEXT);
    }

    private static void printSummary(MpiSortRequest request, MpiSortResponse response, PrintStream out) {
        MpiNodeInfo node = response.nodeInfo();
        MpiTimingMetrics timing = response.timing();

        if (!response.isCoordinator()) {
            out.printf(
                    Locale.ROOT,
                    WORKER_SUMMARY_FORMAT,
                    node.localNode(),
                    node.rowsProcessedLocally(),
                    MatrixTextFormatter.formatDuration(timing.localSortNanos()),
                    MatrixTextFormatter.formatDuration(timing.totalMpiNanos()),
                    response.sortedValid() ? YES : NO
            );
            return;
        }

        MatrixGenerationSpec spec = request.spec();
        String typeLabel = spec.fractional() ? TYPE_FRACTIONAL : TYPE_INTEGER;

        out.println(DIVIDER);
        out.println(COORDINATOR_HEADER);
        out.printf(
                Locale.ROOT,
                COORDINATOR_SUMMARY_FORMAT,
                node.localNode(),
                node.peerNode(),
                spec.rows(),
                spec.cols(),
                typeLabel,
                spec.seed()
        );
        out.printf(Locale.ROOT, TIMING_GENERATION_FORMAT, MatrixTextFormatter.formatDuration(timing.generationNanos()));
        out.printf(
                Locale.ROOT,
                TIMING_LOCAL_FORMAT,
                node.rowsProcessedLocally(),
                MatrixTextFormatter.formatDuration(timing.localSortNanos())
        );
        out.printf(Locale.ROOT, TIMING_MPI_TOTAL_FORMAT, MatrixTextFormatter.formatDuration(timing.totalMpiNanos()));
        if (request.compareSequential()) {
            out.printf(
                    Locale.ROOT,
                    TIMING_SEQUENTIAL_FORMAT,
                    MatrixTextFormatter.formatDuration(timing.sequentialBaselineNanos())
            );
        }
        out.printf(
                Locale.ROOT,
                VERIFICATION_FORMAT,
                response.sortedValid() ? YES : NO,
                response.matchesSequential() ? YES : NO
        );
        out.println(DIVIDER);
    }

    public MpiSortResponse run(MpiSortRequest request, PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);

        MpiSortResponse response = interactor.execute(request, message -> {
            out.println(message);
            out.flush();
        });

        printSummary(request, response, out);
        out.flush();
        return response;
    }
}
