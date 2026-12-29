package ru.ulstu.sspr.presentation.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.interactor.FindMinBelowDiagonalInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Incoming HTTP adapter for Service #2 (compute server): receives matrices over
 * HTTP, runs the minimum-below-diagonal interactor, logs request/response
 * details with container identity, and returns the encoded result.
 */
public final class MatrixComputeHttpServer implements AutoCloseable {
    public static final String COMPUTE_PATH = "/api/min-below-diagonal";
    public static final String HEALTH_PATH = "/health";

    public static final String HEADER_CLIENT_HOST = "X-Client-Host";
    public static final String HEADER_SERVER_HOST = "X-Server-Host";
    public static final String HEADER_SERVER_ADDRESS = "X-Server-Address";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    private static final String METHOD_POST = "POST";
    private static final String HEADER_CONTENT_TYPE = "Content-Type";
    private static final String CONTENT_TYPE_TEXT_PLAIN = "text/plain; charset=utf-8";

    private static final String SCHEME_HTTP = "http://";
    private static final String HOST_PORT_SEPARATOR = ":";
    private static final String WILDCARD_IPV4 = "0.0.0.0";
    private static final String WILDCARD_IPV6 = "::";
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final String DEFAULT_CONTAINER_HOST = "matrix-server";
    private static final String UNKNOWN_CLIENT = "unknown";

    private static final int HTTP_OK = 200;
    private static final int HTTP_BAD_REQUEST = 400;
    private static final int HTTP_METHOD_NOT_ALLOWED = 405;
    private static final int HTTP_INTERNAL_ERROR = 500;
    private static final int BACKLOG = 0;
    private static final int STOP_DELAY_SECONDS = 0;

    private static final String HEALTH_BODY_FORMAT = "OK host=%s ip=%s\n";
    private static final String ERROR_PREFIX = "ERROR=";
    private static final String NEWLINE = "\n";
    private static final String ERROR_METHOD_NOT_ALLOWED_BODY = "ERROR=Method not allowed; use POST\n";

    private static final String ERR_NULL_INTERACTOR = "interactor must not be null";
    private static final String ERR_NULL_CODEC = "codec must not be null";
    private static final String ERR_NULL_OUT = "out must not be null";

    private static final String LOG_LISTENING_FORMAT = "[ComputeService %s (%s)] Listening on http://%s:%d%s%n";
    private static final String LOG_REQUEST_FORMAT =
            "[%s] [ComputeService #%d] Request from %s (client=%s): matrix %dx%d%n";
    private static final String LOG_RESULT_FORMAT = "[%s] [ComputeService #%d] Computed result: %s%n";
    private static final String LOG_RESPONSE_SENT_FORMAT =
            "[%s] [ComputeService #%d] Sending HTTP 200 response back to %s%n";
    private static final String LOG_VALIDATION_ERROR_FORMAT =
            "[%s] [ComputeService #%d] Validation error from %s: %s%n";
    private static final String LOG_INTERNAL_ERROR_FORMAT = "[%s] [ComputeService #%d] Internal error: %s%n";

    private final HttpServer server;
    private final ExecutorService executor;
    private final FindMinBelowDiagonalInteractor interactor;
    private final MatrixCodecPort codec;
    private final PrintStream out;
    private final AtomicLong requestCounter;
    private final String containerHost;
    private final String containerIp;

    public MatrixComputeHttpServer(
            String host,
            int port,
            FindMinBelowDiagonalInteractor interactor,
            MatrixCodecPort codec,
            PrintStream out
    ) throws IOException {
        this.interactor = Objects.requireNonNull(interactor, ERR_NULL_INTERACTOR);
        this.codec = Objects.requireNonNull(codec, ERR_NULL_CODEC);
        this.out = Objects.requireNonNull(out, ERR_NULL_OUT);

        this.requestCounter = new AtomicLong(0L);
        this.containerHost = resolveLocalHostName();
        this.containerIp = resolveLocalHostAddress();

        this.executor = Executors.newCachedThreadPool();
        this.server = HttpServer.create(new InetSocketAddress(host, port), BACKLOG);
        this.server.createContext(COMPUTE_PATH, this::handleCompute);
        this.server.createContext(HEALTH_PATH, this::handleHealth);
        this.server.setExecutor(this.executor);
    }

    @Override
    public void close() {
        server.stop(STOP_DELAY_SECONDS);
        executor.shutdownNow();
    }

    private static String resolveLocalHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ex) {
            return DEFAULT_CONTAINER_HOST;
        }
    }

    private static String resolveLocalHostAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException ex) {
            return LOOPBACK_HOST;
        }
    }

    private static void sendResponse(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(HEADER_CONTENT_TYPE, CONTENT_TYPE_TEXT_PLAIN);
        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    public void start() {
        server.start();
        out.printf(
                LOG_LISTENING_FORMAT,
                containerHost,
                containerIp,
                server.getAddress().getHostString(),
                getPort(),
                COMPUTE_PATH
        );
        out.flush();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public String getBaseUrl() {
        String host = server.getAddress().getHostString();
        if (WILDCARD_IPV4.equals(host) || WILDCARD_IPV6.equals(host)) {
            host = LOOPBACK_HOST;
        }
        return SCHEME_HTTP + host + HOST_PORT_SEPARATOR + getPort();
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set(HEADER_SERVER_HOST, containerHost);
        exchange.getResponseHeaders().set(HEADER_SERVER_ADDRESS, containerIp);
        sendResponse(exchange, HTTP_OK, String.format(HEALTH_BODY_FORMAT, containerHost, containerIp));
    }

    private void handleCompute(HttpExchange exchange) throws IOException {
        long requestId = requestCounter.incrementAndGet();
        if (!METHOD_POST.equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, HTTP_METHOD_NOT_ALLOWED, ERROR_METHOD_NOT_ALLOWED_BODY);
            return;
        }

        String clientHeader = exchange.getRequestHeaders().getFirst(HEADER_CLIENT_HOST);
        String clientLabel = clientHeader != null ? clientHeader : UNKNOWN_CLIENT;
        String remoteAddr = String.valueOf(exchange.getRemoteAddress());

        try {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Matrix matrix = codec.decodeMatrix(requestBody);
            ComputeResponse response = interactor.execute(matrix);

            Instant now = Instant.now();
            out.printf(LOG_REQUEST_FORMAT, now, requestId, remoteAddr, clientLabel, matrix.rows(), matrix.cols());
            out.printf(LOG_RESULT_FORMAT, now, requestId, MatrixTextFormatter.formatSummary(response));
            out.printf(LOG_RESPONSE_SENT_FORMAT, now, requestId, remoteAddr);
            out.flush();

            exchange.getResponseHeaders().set(HEADER_SERVER_HOST, containerHost);
            exchange.getResponseHeaders().set(HEADER_SERVER_ADDRESS, containerIp);
            exchange.getResponseHeaders().set(HEADER_REQUEST_ID, Long.toString(requestId));
            sendResponse(exchange, HTTP_OK, codec.encodeResponse(response));
        } catch (IllegalArgumentException ex) {
            out.printf(LOG_VALIDATION_ERROR_FORMAT, Instant.now(), requestId, remoteAddr, ex.getMessage());
            out.flush();
            sendResponse(exchange, HTTP_BAD_REQUEST, ERROR_PREFIX + ex.getMessage() + NEWLINE);
        } catch (Exception ex) {
            out.printf(LOG_INTERNAL_ERROR_FORMAT, Instant.now(), requestId, ex.getMessage());
            out.flush();
            sendResponse(exchange, HTTP_INTERNAL_ERROR, ERROR_PREFIX + ex.getMessage() + NEWLINE);
        }
    }
}
