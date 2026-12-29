package ru.ulstu.sspr.main;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Locale;

import ru.ulstu.sspr.application.interactor.FindMinBelowDiagonalInteractor;
import ru.ulstu.sspr.application.interactor.SubmitMatrixInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixDiagonalService;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;
import ru.ulstu.sspr.infrastructure.http.HttpMatrixComputeAdapter;
import ru.ulstu.sspr.presentation.cli.MatrixCliRunner;
import ru.ulstu.sspr.presentation.http.MatrixComputeHttpServer;

/**
 * Unified composition root for Lab 1.5.
 * Runs embedded HTTP compute server + CLI client over loopback HTTP by default,
 * and supports standalone --mode server / --mode client for service separation.
 */
public final class Application {
    private static final String EMBEDDED_HOST = "127.0.0.1";
    private static final int EPHEMERAL_PORT = 0;

    private static final int DEFAULT_SIZE = 4;
    private static final double DEFAULT_MIN = -20.0;
    private static final double DEFAULT_MAX = 50.0;
    private static final long DEFAULT_SEED = 20L;

    private static final String ARG_MODE = "--mode";
    private static final String MODE_SERVER = "server";
    private static final String MODE_CLIENT = "client";

    private static final String ARG_MATRIX = "--matrix";
    private static final String ARG_SIZE = "--size";
    private static final String ARG_MIN = "--min";
    private static final String ARG_MAX = "--max";
    private static final String ARG_FRACTIONAL = "--fractional";
    private static final String ARG_SEED = "--seed";
    private static final String ARG_INTERACTIVE = "--interactive";
    private static final String ARG_INTERACTIVE_SHORT = "-i";
    private static final String ARG_HELP = "--help";
    private static final String ARG_HELP_SHORT = "-h";

    private static final String ERR_MISSING_VALUE_FORMAT = "Missing value for option %s";
    private static final String ERR_UNKNOWN_MODE_FORMAT = "Unknown mode: %s (expected server or client)";
    private static final String BANNER =
            "=== SSPR Lab 1.5 | Variant 20 (Task 10: minimum element below main diagonal) ===";
    private static final String USAGE_TEXT = """
            Usage:
              matrix-app [--size N] [--min A] [--max B] [--fractional] [--seed S]
              matrix-app --matrix "10,2,3;7,5,1;-4,8,9"
              matrix-app --interactive
              matrix-app --mode server [--host 0.0.0.0] [--port 8090]
              matrix-app --mode client --server http://host:8090 [--matrix ...]""";

    private Application() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        run(args, System.in, System.out);
    }

    public static void run(String[] args, InputStream in, PrintStream out) throws IOException, InterruptedException {
        if (args.length >= 2 && ARG_MODE.equals(args[0])) {
            dispatchMode(args[1], Arrays.copyOfRange(args, 2, args.length), in, out);
            return;
        }

        String inlineMatrix = null;
        int size = DEFAULT_SIZE;
        double min = DEFAULT_MIN;
        double max = DEFAULT_MAX;
        boolean fractional = false;
        long seed = DEFAULT_SEED;
        boolean interactive = false;

        int index = 0;
        while (index < args.length) {
            switch (args[index]) {
                case ARG_MATRIX -> {
                    inlineMatrix = requireOptionValue(args, index);
                    index += 2;
                }
                case ARG_SIZE -> {
                    size = Integer.parseInt(requireOptionValue(args, index));
                    index += 2;
                }
                case ARG_MIN -> {
                    min = Double.parseDouble(requireOptionValue(args, index));
                    index += 2;
                }
                case ARG_MAX -> {
                    max = Double.parseDouble(requireOptionValue(args, index));
                    index += 2;
                }
                case ARG_SEED -> {
                    seed = Long.parseLong(requireOptionValue(args, index));
                    index += 2;
                }
                case ARG_FRACTIONAL -> {
                    fractional = true;
                    index++;
                }
                case ARG_INTERACTIVE, ARG_INTERACTIVE_SHORT -> {
                    interactive = true;
                    index++;
                }
                case ARG_HELP, ARG_HELP_SHORT -> {
                    out.println(USAGE_TEXT);
                    return;
                }
                default -> index++;
            }
        }

        out.println(BANNER);

        MatrixDiagonalService diagonalService = new MatrixDiagonalService();
        FindMinBelowDiagonalInteractor findInteractor = new FindMinBelowDiagonalInteractor(diagonalService);
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                EMBEDDED_HOST, EPHEMERAL_PORT, findInteractor, codec, out
        )) {
            server.start();

            MatrixComputePort computePort = new HttpMatrixComputeAdapter(server.getBaseUrl(), codec);
            SubmitMatrixInteractor submitInteractor = new SubmitMatrixInteractor(computePort);
            MatrixCliRunner cliRunner = new MatrixCliRunner(submitInteractor, codec, in, out);

            Matrix matrix = cliRunner.resolveMatrix(interactive, inlineMatrix, size, min, max, fractional, seed);
            cliRunner.submitAndDisplay(matrix);
        }
    }

    private static void dispatchMode(String mode, String[] rest, InputStream in, PrintStream out)
            throws IOException, InterruptedException {
        if (MODE_SERVER.equalsIgnoreCase(mode)) {
            ServerMain.run(rest, out);
            return;
        }
        if (MODE_CLIENT.equalsIgnoreCase(mode)) {
            ClientMain.run(rest, in, out);
            return;
        }

        throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_UNKNOWN_MODE_FORMAT, mode));
    }

    private static String requireOptionValue(String[] args, int optionIndex) {
        if (optionIndex + 1 >= args.length) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_MISSING_VALUE_FORMAT, args[optionIndex]));
        }
        return args[optionIndex + 1];
    }
}
