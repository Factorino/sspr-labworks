package ru.ulstu.sspr.integration;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.interactor.FindMinBelowDiagonalInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.service.MatrixDiagonalService;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;
import ru.ulstu.sspr.presentation.http.MatrixComputeHttpServer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixComputeHttpServerTest {
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final int EPHEMERAL_PORT = 0;
    private static final double EPSILON = 1e-9;

    @Test
    void healthEndpointReturnsContainerIdentityHeaders() throws IOException, InterruptedException {
        ByteArrayOutputStream serverLog = new ByteArrayOutputStream();
        FindMinBelowDiagonalInteractor interactor = new FindMinBelowDiagonalInteractor(new MatrixDiagonalService());
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                LOOPBACK_HOST,
                EPHEMERAL_PORT,
                interactor,
                codec,
                new PrintStream(serverLog, true, StandardCharsets.UTF_8)
        )) {
            server.start();

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(server.getBaseUrl() + MatrixComputeHttpServer.HEALTH_PATH))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            assertEquals(200, response.statusCode());
            assertTrue(response.body().startsWith("OK host="));
            assertTrue(response.headers().firstValue(MatrixComputeHttpServer.HEADER_SERVER_HOST).isPresent());
            assertTrue(response.headers().firstValue(MatrixComputeHttpServer.HEADER_SERVER_ADDRESS).isPresent());
        }
    }

    @Test
    void computeEndpointReturnsResultAndServiceHeaders() throws IOException, InterruptedException {
        ByteArrayOutputStream serverLog = new ByteArrayOutputStream();
        FindMinBelowDiagonalInteractor interactor = new FindMinBelowDiagonalInteractor(new MatrixDiagonalService());
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                LOOPBACK_HOST,
                EPHEMERAL_PORT,
                interactor,
                codec,
                new PrintStream(serverLog, true, StandardCharsets.UTF_8)
        )) {
            server.start();

            Matrix matrix = new Matrix(new double[][]{
                    {-50, 10, 20},
                    { 15, -40, 30},
                    {  8, -11, -30}
            });

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(server.getBaseUrl() + MatrixComputeHttpServer.COMPUTE_PATH))
                    .header("Content-Type", "text/plain; charset=utf-8")
                    .header(MatrixComputeHttpServer.HEADER_CLIENT_HOST, "test-client")
                    .POST(HttpRequest.BodyPublishers.ofString(codec.encodeMatrix(matrix), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            ComputeResponse decoded = codec.decodeResponse(response.body());

            assertEquals(200, response.statusCode());
            assertEquals(-11.0, decoded.value(), EPSILON);
            assertEquals(2, decoded.row());
            assertEquals(1, decoded.column());
            assertEquals(3, decoded.elementsChecked());
            assertEquals("1", response.headers().firstValue(MatrixComputeHttpServer.HEADER_REQUEST_ID).orElse(""));
            assertTrue(serverLog.toString(StandardCharsets.UTF_8).contains("Computed result: min = -11"));
        }
    }

    @Test
    void computeEndpointReturnsHttp400ForInvalidMatrix() throws IOException, InterruptedException {
        ByteArrayOutputStream serverLog = new ByteArrayOutputStream();
        FindMinBelowDiagonalInteractor interactor = new FindMinBelowDiagonalInteractor(new MatrixDiagonalService());
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                LOOPBACK_HOST,
                EPHEMERAL_PORT,
                interactor,
                codec,
                new PrintStream(serverLog, true, StandardCharsets.UTF_8)
        )) {
            server.start();

            Matrix oneByOne = new Matrix(new double[][]{{42.0}});
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(server.getBaseUrl() + MatrixComputeHttpServer.COMPUTE_PATH))
                    .header("Content-Type", "text/plain; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(codec.encodeMatrix(oneByOne), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            assertEquals(400, response.statusCode());
            assertTrue(response.body().startsWith("ERROR="));
        }
    }
}
