package ru.ulstu.sspr.integration;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.ComputeResponse;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientServerFlowTest {
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final int EPHEMERAL_PORT = 0;
    private static final double EPSILON = 1e-9;

    @Test
    void clientAndComputeServiceExchangeMatrixAndResultOverHttp() throws IOException {
        ByteArrayOutputStream serverLog = new ByteArrayOutputStream();
        ByteArrayOutputStream clientLog = new ByteArrayOutputStream();

        FindMinBelowDiagonalInteractor findInteractor = new FindMinBelowDiagonalInteractor(new MatrixDiagonalService());
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                LOOPBACK_HOST,
                EPHEMERAL_PORT,
                findInteractor,
                codec,
                new PrintStream(serverLog, true, StandardCharsets.UTF_8)
        )) {
            server.start();

            MatrixComputePort computePort = new HttpMatrixComputeAdapter(server.getBaseUrl(), codec);
            SubmitMatrixInteractor submitInteractor = new SubmitMatrixInteractor(computePort);
            MatrixCliRunner cliRunner = new MatrixCliRunner(
                    submitInteractor,
                    codec,
                    new PrintStream(clientLog, true, StandardCharsets.UTF_8)
            );

            Matrix matrix = new Matrix(new double[][]{
                    {-50, 10, 20},
                    { 15, -40, 30},
                    {  8, -11, -30}
            });

            ComputeResponse response = cliRunner.submitAndDisplay(matrix);

            assertEquals(-11.0, response.value(), EPSILON);
            assertEquals(2, response.row());
            assertEquals(1, response.column());
            assertEquals(3, response.elementsChecked());

            String serverOut = serverLog.toString(StandardCharsets.UTF_8);
            String clientOut = clientLog.toString(StandardCharsets.UTF_8);
            assertTrue(serverOut.contains("[ComputeService] Result: min = -11"));
            assertTrue(clientOut.contains("[Client] Received result from ComputeService: min = -11"));
        }
    }

    @Test
    void computeServiceReturnsHttp400ForInvalidMatrix() throws IOException {
        ByteArrayOutputStream serverLog = new ByteArrayOutputStream();

        FindMinBelowDiagonalInteractor findInteractor = new FindMinBelowDiagonalInteractor(new MatrixDiagonalService());
        MatrixCodecPort codec = new PlainTextMatrixCodec();

        try (MatrixComputeHttpServer server = new MatrixComputeHttpServer(
                LOOPBACK_HOST,
                EPHEMERAL_PORT,
                findInteractor,
                codec,
                new PrintStream(serverLog, true, StandardCharsets.UTF_8)
        )) {
            server.start();

            MatrixComputePort computePort = new HttpMatrixComputeAdapter(server.getBaseUrl(), codec);
            Matrix oneByOne = new Matrix(new double[][]{{42.0}});

            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> computePort.compute(oneByOne));
            assertTrue(ex.getMessage().contains("HTTP 400"));
        }
    }
}
