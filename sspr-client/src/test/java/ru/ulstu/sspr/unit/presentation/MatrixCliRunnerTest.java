package ru.ulstu.sspr.unit.presentation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.application.dto.RemoteComputeResponse;
import ru.ulstu.sspr.application.interactor.SubmitMatrixInteractor;
import ru.ulstu.sspr.application.port.MatrixCodecPort;
import ru.ulstu.sspr.application.port.MatrixComputePort;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;
import ru.ulstu.sspr.presentation.cli.MatrixCliRunner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixCliRunnerTest {
    private static final double EPSILON = 1e-9;

    @Test
    void submitsMatrixAndPrintsRemoteServerMetadataAndResult() {
        MatrixComputePort stubPort = matrix -> new RemoteComputeResponse(
                new ComputeResponse(-11.0, 2, 1, 3),
                200,
                "http://matrix-server:8090/api/min-below-diagonal",
                "172.18.0.2",
                "matrix-server",
                "172.18.0.2",
                "1",
                4L
        );

        SubmitMatrixInteractor interactor = new SubmitMatrixInteractor(stubPort);
        MatrixCodecPort codec = new PlainTextMatrixCodec();
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        MatrixCliRunner runner = new MatrixCliRunner(
                interactor,
                codec,
                "matrix-client (172.18.0.3)",
                "http://matrix-server:8090",
                new ByteArrayInputStream(new byte[0]),
                new PrintStream(output, true, StandardCharsets.UTF_8)
        );

        Matrix matrix = new Matrix(new double[][]{
                {-50, 10, 20},
                { 15, -40, 30},
                {  8, -11, -30}
        });

        RemoteComputeResponse response = runner.submitAndDisplay(matrix);
        String printed = output.toString(StandardCharsets.UTF_8);

        assertEquals(-11.0, response.result().value(), EPSILON);
        assertEquals("matrix-server", response.serverHost());
        assertTrue(printed.contains("Resolved target IP: 172.18.0.2"));
        assertTrue(printed.contains("HTTP 200 from server=matrix-server (172.18.0.2), requestId=#1 in 4 ms"));
        assertTrue(printed.contains("Result: min = -11"));
    }

    @Test
    void rejectsNullMatrixInSubmitInteractor() {
        MatrixComputePort unusedPort = matrix -> {
            throw new AssertionError("Port must not be called for null matrix");
        };
        SubmitMatrixInteractor interactor = new SubmitMatrixInteractor(unusedPort);

        assertThrows(IllegalArgumentException.class, () -> interactor.execute(null));
    }
}
