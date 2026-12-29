package ru.ulstu.sspr.main;

import java.io.IOException;
import java.io.PrintStream;
import java.util.concurrent.CountDownLatch;

import ru.ulstu.sspr.application.interactor.FindMinBelowDiagonalInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.domain.service.MatrixDiagonalService;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;
import ru.ulstu.sspr.presentation.http.MatrixComputeHttpServer;

/**
 * Standalone composition root for Service #2 (matrix compute server).
 */
public final class ServerMain {
    private static final String ENV_SERVER_HOST = "SERVER_HOST";
    private static final String ENV_SERVER_PORT = "SERVER_PORT";
    private static final String DEFAULT_HOST = "0.0.0.0";
    private static final String DEFAULT_PORT = "8090";

    private static final String ARG_HOST = "--host";
    private static final String ARG_PORT = "--port";

    private static final String BANNER = "=== SSPR Lab 1.6 | Service #2: matrix-server (Variant 20 / Task 10) ===";
    private static final String LOG_SHUTTING_DOWN = "[ComputeService] Shutting down...";

    private ServerMain() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        run(args, System.out);
    }

    public static void run(String[] args, PrintStream out) throws IOException, InterruptedException {
        String host = System.getenv().getOrDefault(ENV_SERVER_HOST, DEFAULT_HOST);
        int port = Integer.parseInt(System.getenv().getOrDefault(ENV_SERVER_PORT, DEFAULT_PORT));

        int index = 0;
        while (index < args.length) {
            if (ARG_HOST.equals(args[index]) && index + 1 < args.length) {
                host = args[index + 1];
                index += 2;
            } else if (ARG_PORT.equals(args[index]) && index + 1 < args.length) {
                port = Integer.parseInt(args[index + 1]);
                index += 2;
            } else {
                index++;
            }
        }

        out.println(BANNER);

        MatrixDiagonalService diagonalService = new MatrixDiagonalService();
        FindMinBelowDiagonalInteractor interactor = new FindMinBelowDiagonalInteractor(diagonalService);
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(host, port, interactor, codec, out)) {
            server.start();

            CountDownLatch shutdownLatch = new CountDownLatch(1);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                out.println(LOG_SHUTTING_DOWN);
                shutdownLatch.countDown();
            }));
            shutdownLatch.await();
        }
    }
}
