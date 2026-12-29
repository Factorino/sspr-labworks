package ru.ulstu.sspr.infrastructure.http;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Outgoing HTTP adapter sending matrices to the compute service and decoding responses.
 */
public final class HttpMatrixComputeAdapter implements MatrixComputePort {
    public static final String DEFAULT_COMPUTE_PATH = "/api/min-below-diagonal";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private static final String PATH_SEPARATOR = "/";
    private static final String HEADER_CONTENT_TYPE = "Content-Type";
    private static final String CONTENT_TYPE_TEXT_PLAIN = "text/plain; charset=utf-8";
    private static final int HTTP_OK = 200;

    private static final String ERR_NULL_BASE_URL = "baseUrl must not be null";
    private static final String ERR_NULL_COMPUTE_PATH = "computePath must not be null";
    private static final String ERR_NULL_CODEC = "codec must not be null";
    private static final String ERR_IO_FORMAT = "Failed to call ComputeService at %s%s";
    private static final String ERR_INTERRUPTED = "Interrupted while calling ComputeService";
    private static final String ERR_UNEXPECTED_STATUS_FORMAT = "ComputeService returned HTTP %d: %s";

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String computePath;
    private final MatrixCodecPort codec;

    public HttpMatrixComputeAdapter(String baseUrl, MatrixCodecPort codec) {
        this(baseUrl, DEFAULT_COMPUTE_PATH, codec);
    }

    public HttpMatrixComputeAdapter(String baseUrl, String computePath, MatrixCodecPort codec) {
        Objects.requireNonNull(baseUrl, ERR_NULL_BASE_URL);
        Objects.requireNonNull(computePath, ERR_NULL_COMPUTE_PATH);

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
    public ComputeResponse compute(Matrix matrix) {
        String payload = codec.encodeMatrix(matrix);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + computePath))
                .timeout(REQUEST_TIMEOUT)
                .header(HEADER_CONTENT_TYPE, CONTENT_TYPE_TEXT_PLAIN)
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = sendRequest(request);
        if (response.statusCode() != HTTP_OK) {
            throw new IllegalStateException(
                    String.format(Locale.ROOT, ERR_UNEXPECTED_STATUS_FORMAT, response.statusCode(), response.body().trim())
            );
        }

        return codec.decodeResponse(response.body());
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
