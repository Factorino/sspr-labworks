package ru.ulstu.sspr.main;

import java.util.concurrent.CountDownLatch;

import org.apache.ignite.Ignite;

import ru.ulstu.sspr.application.interactor.IgniteDistributedSortInteractor;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.IgniteGridComputeAdapter;
import ru.ulstu.sspr.infrastructure.parallel.IgniteNodeFactory;
import ru.ulstu.sspr.presentation.cli.IgniteCliConfig;
import ru.ulstu.sspr.presentation.cli.IgniteConsoleRunner;

/**
 * Composition root for Lab 2.6 Apache Ignite distributed compute application.
 * Supports server-node mode, client-node mode, and 2-node embedded cluster mode.
 */
public final class Application {
    private static final int EXIT_ERROR = 1;
    private static final String EMBEDDED_SERVER_1 = "embedded-server-1";
    private static final String EMBEDDED_SERVER_2 = "embedded-server-2";
    private static final String EMBEDDED_CLIENT = "embedded-client";
    private static final String MSG_SERVER_READY_FORMAT =
            "Серверный узел Apache Ignite '%s' запущен (узлов в кластере: %d). Нажмите Ctrl+C для остановки.%n";

    private Application() {
    }

    public static void main(String[] args) {
        IgniteCliConfig config;
        try {
            config = IgniteCliConfig.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            IgniteConsoleRunner.printUsage(System.err);
            System.exit(EXIT_ERROR);
            return;
        }

        if (config.helpRequested()) {
            IgniteConsoleRunner.printUsage(System.out);
            return;
        }

        switch (config.mode()) {
            case SERVER -> runServerNode(config);
            case CLIENT -> runClientBenchmark(config);
            case EMBEDDED -> runEmbeddedCluster(config);
        }
    }

    private static void runServerNode(IgniteCliConfig config) {
        CountDownLatch shutdownLatch = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(shutdownLatch::countDown));

        try (Ignite server = IgniteNodeFactory.startNode(config.nodeName(), false, config.discoveryAddresses())) {
            int nodes = server.cluster().nodes().size();
            System.out.printf(MSG_SERVER_READY_FORMAT, config.nodeName(), nodes);
            shutdownLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void runClientBenchmark(IgniteCliConfig config) {
        Ignite client = IgniteNodeFactory.startNode(config.nodeName(), true, config.discoveryAddresses());
        try (IgniteGridComputeAdapter computeAdapter = new IgniteGridComputeAdapter(client)) {
            executeBenchmark(computeAdapter, config);
        }
    }

    private static void runEmbeddedCluster(IgniteCliConfig config) {
        try (Ignite server1 = IgniteNodeFactory.startNode(EMBEDDED_SERVER_1, false, config.discoveryAddresses());
             Ignite server2 = IgniteNodeFactory.startNode(EMBEDDED_SERVER_2, false, config.discoveryAddresses());
             IgniteGridComputeAdapter computeAdapter = new IgniteGridComputeAdapter(
                     IgniteNodeFactory.startNode(EMBEDDED_CLIENT, true, config.discoveryAddresses())
             )) {
            if (server1.cluster().forServers().nodes().size() < 2 || server2.cluster().forServers().nodes().isEmpty()) {
                throw new IllegalStateException("Failed to form 2-node embedded Apache Ignite cluster");
            }
            executeBenchmark(computeAdapter, config);
        }
    }

    private static void executeBenchmark(IgniteGridComputeAdapter computeAdapter, IgniteCliConfig config) {
        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        ExecutionTimerPort timer = new SystemExecutionTimer();
        IgniteDistributedSortInteractor interactor = new IgniteDistributedSortInteractor(
                generator,
                sortService,
                timer,
                computeAdapter
        );

        IgniteConsoleRunner runner = new IgniteConsoleRunner(interactor);
        runner.run(config.request(), System.out);
    }
}
