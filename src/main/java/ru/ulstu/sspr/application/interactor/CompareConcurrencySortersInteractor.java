package ru.ulstu.sspr.application.interactor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.application.dto.BenchmarkComparisonResponse;
import ru.ulstu.sspr.application.dto.BenchmarkEntry;
import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.Interactor;
import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;

/**
 * Generates one matrix beforehand, creates identical copies for every configured
 * sorting strategy, and benchmarks all strategies on those identical copies.
 */
public final class CompareConcurrencySortersInteractor
        implements Interactor<BenchmarkComparisonRequest, BenchmarkComparisonResponse> {
    private static final int WARMUP_ROWS = 512;
    private static final int WARMUP_COLS = 8;
    private static final String LABEL_GENERATE = "generate";
    private static final String LABEL_COPY = "prepare-copies";

    private static final String ERR_NULL_GENERATOR = "matrixGenerator must not be null";
    private static final String ERR_NULL_SORT_SERVICE = "sortService must not be null";
    private static final String ERR_NULL_TIMER = "executionTimer must not be null";
    private static final String ERR_EMPTY_SORTERS = "sorters must contain at least one strategy";
    private static final String ERR_NULL_REQUEST = "request must not be null";

    private final MatrixGenerator matrixGenerator;
    private final MatrixRowSortService sortService;
    private final ExecutionTimerPort executionTimer;
    private final List<MatrixRowSortPort> sorters;

    public CompareConcurrencySortersInteractor(
            MatrixGenerator matrixGenerator,
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer,
            List<MatrixRowSortPort> sorters
    ) {
        this.matrixGenerator = Objects.requireNonNull(matrixGenerator, ERR_NULL_GENERATOR);
        this.sortService = Objects.requireNonNull(sortService, ERR_NULL_SORT_SERVICE);
        this.executionTimer = Objects.requireNonNull(executionTimer, ERR_NULL_TIMER);
        Objects.requireNonNull(sorters, ERR_EMPTY_SORTERS);
        if (sorters.isEmpty()) {
            throw new IllegalArgumentException(ERR_EMPTY_SORTERS);
        }
        this.sorters = List.copyOf(sorters);
    }

    @Override
    public BenchmarkComparisonResponse execute(BenchmarkComparisonRequest request) {
        Objects.requireNonNull(request, ERR_NULL_REQUEST);

        runWarmup(request);

        TimedResult<Matrix> generated = executionTimer.measure(
                LABEL_GENERATE,
                () -> matrixGenerator.generate(request.spec())
        );

        TimedResult<List<Matrix>> preparedCopies = executionTimer.measure(
                LABEL_COPY,
                () -> createIdenticalCopies(generated.value(), sorters.size())
        );

        List<BenchmarkEntry> entries = executeAllSorters(preparedCopies.value());

        return new BenchmarkComparisonResponse(
                request.spec(),
                request.threads(),
                generated.elapsedNanos(),
                preparedCopies.elapsedNanos(),
                entries
        );
    }

    private void runWarmup(BenchmarkComparisonRequest request) {
        if (request.warmupRuns() == 0) {
            return;
        }
        MatrixGenerationSpec spec = request.spec();
        MatrixGenerationSpec warmupSpec = new MatrixGenerationSpec(
                Math.min(WARMUP_ROWS, spec.rows()),
                Math.min(WARMUP_COLS, spec.cols()),
                spec.minValue(),
                spec.maxValue(),
                spec.fractional(),
                spec.seed()
        );
        Matrix sample = matrixGenerator.generate(warmupSpec);

        for (int i = 0; i < request.warmupRuns(); i++) {
            for (MatrixRowSortPort sorter : sorters) {
                sorter.sortRows(sample.copy());
            }
        }
    }

    private List<Matrix> createIdenticalCopies(Matrix source, int count) {
        List<Matrix> copies = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            copies.add(source.copy());
        }
        return copies;
    }

    private List<BenchmarkEntry> executeAllSorters(List<Matrix> copies) {
        List<BenchmarkEntry> entries = new ArrayList<>(sorters.size());
        Matrix baseline = null;

        for (int i = 0; i < sorters.size(); i++) {
            MatrixRowSortPort sorter = sorters.get(i);
            Matrix copy = copies.get(i);
            TimedResult<Matrix> timed = executionTimer.measure(
                    sorter.algorithmName(),
                    () -> sorter.sortRows(copy)
            );

            Matrix sorted = timed.value();
            boolean valid = sortService.isSortedByFirstElement(sorted);
            if (baseline == null) {
                baseline = sorted;
            }
            boolean matchesBaseline = baseline.equals(sorted);

            entries.add(new BenchmarkEntry(
                    sorter.algorithmName(),
                    timed.elapsedNanos(),
                    valid,
                    matchesBaseline
            ));
        }

        return entries;
    }
}
