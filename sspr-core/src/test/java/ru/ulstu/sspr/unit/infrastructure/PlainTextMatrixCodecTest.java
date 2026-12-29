package ru.ulstu.sspr.unit.infrastructure;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.ComputeResponse;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MinBelowDiagonalResult;
import ru.ulstu.sspr.infrastructure.codec.PlainTextMatrixCodec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlainTextMatrixCodecTest {
    private static final double EPSILON = 1e-9;

    private final PlainTextMatrixCodec codec = new PlainTextMatrixCodec();

    @Test
    void roundTripsMatrixPayload() {
        Matrix original = new Matrix(new double[][]{
                {1.5, -2.0, 3.25},
                {4.0,  5.5, -6.75},
                {7.0,  8.0,  9.0}
        });

        String encoded = codec.encodeMatrix(original);
        Matrix decoded = codec.decodeMatrix(encoded);

        assertEquals(original, decoded);
    }

    @Test
    void parsesInlineMatrixSpecification() {
        Matrix parsed = codec.parseInlineMatrix("10,20,30; 5,1,9; -4,8,2");

        assertEquals(3, parsed.rows());
        assertEquals(3, parsed.cols());
        assertEquals(-4.0, parsed.get(2, 0), EPSILON);
    }

    @Test
    void roundTripsResponsePayload() {
        ComputeResponse original = ComputeResponse.from(new MinBelowDiagonalResult(-15.5, 3, 1, 6));

        String encoded = codec.encodeResponse(original);
        ComputeResponse decoded = codec.decodeResponse(encoded);

        assertEquals(original, decoded);
    }

    @Test
    void rejectsMalformedPayloads() {
        assertThrows(IllegalArgumentException.class, () -> codec.decodeMatrix(""));
        assertThrows(IllegalArgumentException.class, () -> codec.decodeMatrix("2 2\n1 2\n"));
        assertThrows(IllegalArgumentException.class, () -> codec.decodeResponse("VALUE=1.0\nROW=1\n"));
    }
}
