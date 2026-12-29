package ru.ulstu.sspr.main;

import ru.ulstu.sspr.application.interactor.DistributedMpiSortInteractor;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.MpjExpressCommunicator;
import ru.ulstu.sspr.presentation.cli.MpiCliConfig;
import ru.ulstu.sspr.presentation.cli.MpiConsoleRunner;

/**
 * Composition root for Lab 2.4 distributed MPJ Express matrix row-sorting application.
 */
public final class Application {
    private static final int EXIT_ERROR = 1;

    private Application() {
    }

    public static void main(String[] args) {
        try (MpjExpressCommunicator communicator = MpjExpressCommunicator.init(args)) {
            MpiCliConfig config;
            try {
                config = MpiCliConfig.parse(communicator.userArgs());
            } catch (IllegalArgumentException e) {
                if (communicator.rank() == 0) {
                    System.err.println(e.getMessage());
                    MpiConsoleRunner.printUsage(System.err);
                }
                System.exit(EXIT_ERROR);
                return;
            }

            if (config.helpRequested()) {
                if (communicator.rank() == 0) {
                    MpiConsoleRunner.printUsage(System.out);
                }
                return;
            }

            MatrixGenerator generator = new MatrixGenerator();
            MatrixRowSortService sortService = new MatrixRowSortService();
            ExecutionTimerPort timer = new SystemExecutionTimer();

            DistributedMpiSortInteractor interactor = new DistributedMpiSortInteractor(
                    generator,
                    sortService,
                    timer,
                    communicator
            );
            MpiConsoleRunner runner = new MpiConsoleRunner(interactor);
            runner.run(config.request(), System.out);
        }
    }
}
