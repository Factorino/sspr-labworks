package ru.ulstu.sspr.presentation.http;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ru.ulstu.sspr.application.dto.DistributedBenchmarkRequest;
import ru.ulstu.sspr.application.dto.DistributedBenchmarkResponse;
import ru.ulstu.sspr.application.interactor.DistributedBenchmarkInteractor;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Coordinator REST service triggering distributed Variant 20 row sorting across
 * configured worker services and returning timing and verification metrics.
 */
@RestController
@RequestMapping("/api/v1/coordinator")
@Profile({"coordinator", "standalone"})
public class CoordinatorController {
    private static final int DEFAULT_ROWS = 2_000;
    private static final int DEFAULT_COLS = 2_000;
    private static final double DEFAULT_MIN = -10_000.0;
    private static final double DEFAULT_MAX = 10_000.0;
    private static final long DEFAULT_SEED = 2026L;
    private static final String STATUS_UP = "UP";
    private static final String ROLE_COORDINATOR = "coordinator";

    private static final String ERR_NULL_INTERACTOR = "benchmarkInteractor must not be null";

    private final DistributedBenchmarkInteractor benchmarkInteractor;
    private final String nodeId;
    private final List<String> defaultWorkers;

    public CoordinatorController(
            DistributedBenchmarkInteractor benchmarkInteractor,
            @Value("${sspr.node-id:coordinator-node}") String nodeId,
            @Value("${sspr.workers:http://localhost:8080}") List<String> defaultWorkers
    ) {
        this.benchmarkInteractor = Objects.requireNonNull(benchmarkInteractor, ERR_NULL_INTERACTOR);
        this.nodeId = nodeId;
        this.defaultWorkers = List.copyOf(defaultWorkers);
    }

    @GetMapping("/health")
    public CoordinatorHealthResponse health() {
        return new CoordinatorHealthResponse(nodeId, ROLE_COORDINATOR, STATUS_UP, defaultWorkers);
    }

    @GetMapping("/benchmark")
    public DistributedBenchmarkResponse runBenchmarkByQuery(
            @RequestParam(name = "rows", defaultValue = "2000") int rows,
            @RequestParam(name = "cols", defaultValue = "2000") int cols,
            @RequestParam(name = "fractional", defaultValue = "false") boolean fractional,
            @RequestParam(name = "seed", defaultValue = "2026") long seed,
            @RequestParam(name = "compareSequential", defaultValue = "true") boolean compareSequential
    ) {
        MatrixGenerationSpec spec = new MatrixGenerationSpec(
                rows,
                cols,
                DEFAULT_MIN,
                DEFAULT_MAX,
                fractional,
                seed
        );
        return benchmarkInteractor.execute(new DistributedBenchmarkRequest(spec, defaultWorkers, compareSequential));
    }

    @PostMapping("/benchmark")
    public DistributedBenchmarkResponse runBenchmark(@RequestBody(required = false) BenchmarkApiRequest body) {
        BenchmarkApiRequest resolved = body == null ? BenchmarkApiRequest.defaults() : body;
        int rows = resolved.rows() == null ? DEFAULT_ROWS : resolved.rows();
        int cols = resolved.cols() == null ? DEFAULT_COLS : resolved.cols();
        boolean fractional = Boolean.TRUE.equals(resolved.fractional());
        long seed = resolved.seed() == null ? DEFAULT_SEED : resolved.seed();
        boolean compareSeq = resolved.compareSequential() == null || resolved.compareSequential();
        List<String> workers = (resolved.workers() == null || resolved.workers().isEmpty())
                ? defaultWorkers
                : resolved.workers();

        MatrixGenerationSpec spec = new MatrixGenerationSpec(
                rows,
                cols,
                DEFAULT_MIN,
                DEFAULT_MAX,
                fractional,
                seed
        );
        return benchmarkInteractor.execute(new DistributedBenchmarkRequest(spec, workers, compareSeq));
    }

    public record CoordinatorHealthResponse(
            String nodeId,
            String role,
            String status,
            List<String> configuredWorkers
    ) {
    }

    public record BenchmarkApiRequest(
            Integer rows,
            Integer cols,
            Boolean fractional,
            Long seed,
            Boolean compareSequential,
            List<String> workers
    ) {
        static BenchmarkApiRequest defaults() {
            return new BenchmarkApiRequest(null, null, null, null, null, null);
        }
    }
}
