package ru.ulstu.sspr.unit.infrastructure;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.infrastructure.codec.BinaryMatrixChunkCodec;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BinaryMatrixChunkCodecTest {
    private static final double EPSILON = 1e-9;

    private final BinaryMatrixChunkCodec codec = new BinaryMatrixChunkCodec();

    @Test
    void encodesAndDecodesRectangularDoubleChunksLosslessly() {
        double[][] source = {
                {-12.5, 0.0, 3.25},
                {42.0, -7.75, 19.5}
        };

        byte[] payload = codec.encode(source, 3);
        double[][] decoded = codec.decode(payload);

        assertEquals(2, decoded.length);
        assertArrayEquals(source[0], decoded[0], EPSILON);
        assertArrayEquals(source[1], decoded[1], EPSILON);
    }

    @Test
    void rejectsEmptyChunksAndCorruptedPayloads() {
        assertThrows(IllegalArgumentException.class, () -> codec.encode(new double[0][], 2));
        assertThrows(IllegalArgumentException.class, () -> codec.encode(new double[][]{{1.0}}, 0));
        assertThrows(IllegalArgumentException.class, () -> codec.decode(new byte[]{1, 2, 3}));
        assertThrows(IllegalArgumentException.class, () -> codec.decode(new byte[12]));
    }
}
