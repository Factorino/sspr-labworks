package ru.ulstu.sspr.presentation.cli;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.application.dto.BenchmarkComparisonResponse;
import ru.ulstu.sspr.application.dto.BenchmarkEntry;
import ru.ulstu.sspr.application.interactor.CompareConcurrencySortersInteractor;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Console presentation adapter executing the Lab 2.3 Java Concurrency benchmark
 * and printing a structured comparison table.
 */
public final class ConcurrencyBenchmarkRunner {
    private static final String HEADER_LINE =
            "=== ССПР ЛР 2.3: Java Concurrency (вариант 20 — сортировка строк по первому элементу) ===";
    private static final String DIVIDER_LINE =
            "--------------------------------------------------------------------------------";
    private static final String MATRIX_INFO_FORMAT =
            "Матрица: %dx%d (%s, диапазон [%.2f, %.2f], seed=%d)%n";
    private static final String RUNTIME_INFO_FORMAT =
            "Потоков пула: %d | Доступно CPU: %d | Прогрев JIT: %d%n";
    private static final String PREP_INFO_FORMAT =
            "Генерация исходной матрицы: %s | Подготовка 3 одинаковых копий: %s%n";
    private static final String TABLE_HEADER_FORMAT =
            "%-22s | %-14s | %-12s | %-10s | %s%n";
    private static final String TABLE_ROW_FORMAT =
            "%-22s | %-14s | %-12s | %-10s | %s%n";
    private static final String SPEEDUP_FORMAT = "%.2fx";
    private static final String VERIFICATION_FORMAT =
            "Итог проверки: все 3 алгоритма отсортировали копии корректно и идентично = %s%n";

    private static final String COL_ALGORITHM = "Алгоритм";
    private static final String COL_DURATION = "Время";
    private static final String COL_SPEEDUP = "Ускорение";
    private static final String COL_SORTED = "Корректно";
    private static final String COL_IDENTICAL = "Идентично";
    private static final String TYPE_FRACTIONAL = "double";
    private static final String TYPE_INTEGER = "int";
    private static final String YES = "ДА";
    private static final String NO = "НЕТ";
    private static final String NA_SPEEDUP = "n/a";

    private static final String USAGE_TEXT =
            "Usage: java -jar sspr-2.0.0.jar [options]\n"
                    + "  --size <N>        Square matrix size N x N (default: 2000)\n"
                    + "  --rows <R>        Row count (default: 2000)\n"
                    + "  --cols <C>        Column count (default: 2000)\n"
                    + "  --min <V>         Minimum element value (default: -10000)\n"
                    + "  --max <V>         Maximum element value (default: 10000)\n"
                    + "  --fractional      Generate fractional double values instead of integers\n"
                    + "  --threads <T>     Worker threads for ThreadPoolExecutor / ForkJoinPool\n"
                    + "  --seed <S>        Deterministic RNG seed (default: 2026)\n"
                    + "  --warmup <W>      JIT warmup passes before timed run (default: 1)\n"
                    + "  --help, -h        Print this help message";

    private static final String ERR_NULL_INTERACTOR = "interactor must not be null";
    private static final String ERR_NULL_OUT = "out must not be null";

    private final CompareConcurrencySortersInteractor interactor;

    public ConcurrencyBenchmarkRunner(CompareConcurrencySortersInteractor interactor) {
        this.interactor = Objects.requireNonNull(interactor, ERR_NULL_INTERACTOR);
    }

    public static void printUsage(PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);
        out.println(USAGE_TEXT);
    }

    private static String formatSpeedup(long baselineNanos, long currentNanos) {
        if (currentNanos <= 0L) {
            return NA_SPEEDUP;
        }
        return String.format(Locale.ROOT, SPEEDUP_FORMAT, (double) baselineNanos / currentNanos);
    }

    public BenchmarkComparisonResponse run(BenchmarkComparisonRequest request, PrintStream out) {
        Objects.requireNonNull(out, ERR_NULL_OUT);

        BenchmarkComparisonResponse response = interactor.execute(request);
        printReport(response, request.warmupRuns(), out);
        return response;
    }

    private void printReport(BenchmarkComparisonResponse response, int warmupRuns, PrintStream out) {
        MatrixGenerationSpec spec = response.spec();
        String typeLabel = spec.fractional() ? TYPE_FRACTIONAL : TYPE_INTEGER;

        out.println(HEADER_LINE);
        out.printf(
                Locale.ROOT,
                MATRIX_INFO_FORMAT,
                spec.rows(),
                spec.cols(),
                typeLabel,
                spec.minValue(),
                spec.maxValue(),
                spec.seed()
        );
        out.printf(
                Locale.ROOT,
                RUNTIME_INFO_FORMAT,
                response.threads(),
                Runtime.getRuntime().availableProcessors(),
                warmupRuns
        );
        out.printf(
                Locale.ROOT,
                PREP_INFO_FORMAT,
                MatrixTextFormatter.formatDuration(response.generationNanos()),
                MatrixTextFormatter.formatDuration(response.copyNanos())
        );
        out.println(DIVIDER_LINE);
        out.printf(
                Locale.ROOT,
                TABLE_HEADER_FORMAT,
                COL_ALGORITHM,
                COL_DURATION,
                COL_SPEEDUP,
                COL_SORTED,
                COL_IDENTICAL
        );
        out.println(DIVIDER_LINE);

        long baselineNanos = response.entries().isEmpty() ? 0L : response.entries().get(0).elapsedNanos();
        for (BenchmarkEntry entry : response.entries()) {
            out.printf(
                    Locale.ROOT,
                    TABLE_ROW_FORMAT,
                    entry.algorithmName(),
                    MatrixTextFormatter.formatDuration(entry.elapsedNanos()),
                    formatSpeedup(baselineNanos, entry.elapsedNanos()),
                    entry.sortedValid() ? YES : NO,
                    entry.matchesBaseline() ? YES : NO
            );
        }

        out.println(DIVIDER_LINE);
        out.printf(
                Locale.ROOT,
                VERIFICATION_FORMAT,
                response.allValidAndIdentical() ? YES : NO
        );
    }
}
