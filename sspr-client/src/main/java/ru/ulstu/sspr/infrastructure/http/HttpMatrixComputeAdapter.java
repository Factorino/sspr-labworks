package ru.ulstu.sspr.infrastructure.http;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.dto.RemoteComputeResponse;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Outgoing HTTP adapter sending matrices to the remote compute service container
 * and collecting response headers and round-trip latency metadata.
 */
public final class HttpMatrixComputeAdapter implements MatrixComputePort {
    public static final String DEFAULT_COMPUTE_PATH = "/api/min-below-diagonal";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final long NANOS_PER_MILLISECOND = 1_000_000L;

    private static final String PATH_SEPARATOR = "/";
    private static final String HEADER_CONTENT_TYPE = "Content-Type";
    private static final String CONTENT_TYPE_TEXT_PLAIN = "text/plain; charset=utf-8";
    private static final String HEADER_CLIENT_HOST = "X-Client-Host";
    private static final String HEADER_SERVER_HOST = "X-Server-Host";
    private static final String HEADER_SERVER_ADDRESS = "X-Server-Address";
    private static final String HEADER_REQUEST_ID = "X-Request-Id";

    private static final int HTTP_OK = 200;
    private static final String UNKNOWN_VALUE = "unknown";
    private static final String MISSING_REQUEST_ID = "-";

    private static final String ERR_NULL_BASE_URL = "baseUrl must not be null";
    private static final String ERR_NULL_COMPUTE_PATH = "computePath must not be null";
    private static final String ERR_NULL_CLIENT_HOST = "clientHost must not be null";
    private static final String ERR_NULL_CODEC = "codec must not be null";
    private static final String ERR_RESOLVE_HOST_FORMAT = "Failed to resolve ComputeService host for %s";
    private static final String ERR_IO_FORMAT = "Failed to call ComputeService at %s%s";
    private static final String ERR_INTERRUPTED = "Interrupted while calling ComputeService";
    private static final String ERR_UNEXPECTED_STATUS_FORMAT = "ComputeService returned HTTP %d: %s";

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String computePath;
    private final String clientHost;
    private final MatrixCodecPort codec;

    public HttpMatrixComputeAdapter(String baseUrl, String clientHost, MatrixCodecPort codec) {
        this(baseUrl, DEFAULT_COMPUTE_PATH, clientHost, codec);
    }

    public HttpMatrixComputeAdapter(String baseUrl, String computePath, String clientHost, MatrixCodecPort codec) {
        Objects.requireNonNull(baseUrl, ERR_NULL_BASE_URL);
        Objects.requireNonNull(computePath, ERR_NULL_COMPUTE_PATH);

        this.clientHost = Objects.requireNonNull(clientHost, ERR_NULL_CLIENT_HOST);
        this.codec = Objects.requireNonNull(codec, ERR_NULL_CODEC);
        this.baseUrl = baseUrl.endsWith(PATH_SEPARATOR)
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        this.computePath = computePath.startsWith(PATH_SEPARATOR)
                ? computePath
                : PATH_SEPARATOR + computePath;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
    }

    @Override
    public RemoteComputeResponse compute(Matrix matrix) {
        String targetEndpoint = baseUrl + computePath;
        String resolvedTargetIp = resolveTargetAddress();
        String payload = codec.encodeMatrix(matrix);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(targetEndpoint))
                .timeout(REQUEST_TIMEOUT)
                .header(HEADER_CONTENT_TYPE, CONTENT_TYPE_TEXT_PLAIN)
                .header(HEADER_CLIENT_HOST, clientHost)
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        long startNanos = System.nanoTime();
        HttpResponse<String> response = sendRequest(request);
        long elapsedMs = (System.nanoTime() - startNanos) / NANOS_PER_MILLISECOND;

        if (response.statusCode() != HTTP_OK) {
            throw new IllegalStateException(
                    String.format(Locale.ROOT, ERR_UNEXPECTED_STATUS_FORMAT, response.statusCode(), response.body().trim())
            );
        }

        ComputeResponse decoded = codec.decodeResponse(response.body());
        String serverHost = response.headers().firstValue(HEADER_SERVER_HOST).orElse(UNKNOWN_VALUE);
        String serverAddress = response.headers().firstValue(HEADER_SERVER_ADDRESS).orElse(UNKNOWN_VALUE);
        String requestId = response.headers().firstValue(HEADER_REQUEST_ID).orElse(MISSING_REQUEST_ID);

        return new RemoteComputeResponse(
                decoded,
                response.statusCode(),
                targetEndpoint,
                resolvedTargetIp,
                serverHost,
                serverAddress,
                requestId,
                elapsedMs
        );
    }

    private String resolveTargetAddress() {
        try {
            URI uri = URI.create(baseUrl);
            return InetAddress.getByName(uri.getHost()).getHostAddress();
        } catch (UnknownHostException ex) {
            throw new UncheckedIOException(String.format(Locale.ROOT, ERR_RESOLVE_HOST_FORMAT, baseUrl), ex);
        }
    }

    private HttpResponse<String> sendRequest(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new UncheckedIOException(String.format(Locale.ROOT, ERR_IO_FORMAT, baseUrl, computePath), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ERR_INTERRUPTED, ex);
        }
    }
}
