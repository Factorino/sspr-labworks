package ru.ulstu.sspr.main;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;

import ru.ulstu.sspr.application.interactor.SubmitMatrixInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;
import ru.ulstu.sspr.infrastructure.http.HttpMatrixComputeAdapter;
import ru.ulstu.sspr.presentation.cli.MatrixCliRunner;

/**
 * Standalone composition root for Service #1 (matrix CLI client).
 */
public final class ClientMain {
    private static final String ENV_COMPUTE_SERVER_URL = "COMPUTE_SERVER_URL";
    private static final String DEFAULT_SERVER_URL = "http://matrix-server:8090";
    private static final String DEFAULT_CLIENT_HOST = "matrix-client";
    private static final String DEFAULT_CLIENT_IP = "127.0.0.1";
    private static final String IDENTITY_FORMAT = "%s (%s)";

    private static final int DEFAULT_SIZE = 4;
    private static final double DEFAULT_MIN = -20.0;
    private static final double DEFAULT_MAX = 50.0;
    private static final long DEFAULT_SEED = 20L;

    private static final String ARG_SERVER = "--server";
    private static final String ARG_MATRIX = "--matrix";
    private static final String ARG_SIZE = "--size";
    private static final String ARG_MIN = "--min";
    private static final String ARG_MAX = "--max";
    private static final String ARG_FRACTIONAL = "--fractional";
    private static final String ARG_SEED = "--seed";
    private static final String ARG_INTERACTIVE = "--interactive";
    private static final String ARG_INTERACTIVE_SHORT = "-i";

    private static final String BANNER = "=== SSPR Lab 1.6 | Service #1: matrix-client (Variant 20 / Task 10) ===";
    private static final String ERR_MISSING_VALUE_FORMAT = "Missing value for option %s";

    private ClientMain() {
    }

    public static void main(String[] args) throws IOException {
        run(args, System.in, System.out);
    }

    public static void run(String[] args, InputStream in, PrintStream out) throws IOException {
        String serverUrl = System.getenv().getOrDefault(ENV_COMPUTE_SERVER_URL, DEFAULT_SERVER_URL);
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
                case ARG_SERVER -> {
                    serverUrl = requireOptionValue(args, index);
                    index += 2;
                }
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
                default -> index++;
            }
        }

        out.println(BANNER);

        String clientIdentity = resolveLocalClientIdentity();
        MatrixCodecPort codec = new PlainTextMatrixCodec();
        MatrixComputePort computePort = new HttpMatrixComputeAdapter(serverUrl, clientIdentity, codec);
        SubmitMatrixInteractor submitInteractor = new SubmitMatrixInteractor(computePort);
        MatrixCliRunner cliRunner = new MatrixCliRunner(submitInteractor, codec, clientIdentity, serverUrl, in, out);

        Matrix matrix = cliRunner.resolveMatrix(interactive, inlineMatrix, size, min, max, fractional, seed);
        cliRunner.submitAndDisplay(matrix);
    }

    private static String resolveLocalClientIdentity() {
        try {
            InetAddress local = InetAddress.getLocalHost();
            return String.format(Locale.ROOT, IDENTITY_FORMAT, local.getHostName(), local.getHostAddress());
        } catch (UnknownHostException ex) {
            return String.format(Locale.ROOT, IDENTITY_FORMAT, DEFAULT_CLIENT_HOST, DEFAULT_CLIENT_IP);
        }
    }

    private static String requireOptionValue(String[] args, int optionIndex) {
        if (optionIndex + 1 >= args.length) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, ERR_MISSING_VALUE_FORMAT, args[optionIndex]));
        }
        return args[optionIndex + 1];
    }
}
