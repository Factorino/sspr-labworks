package ru.ulstu.sspr.application.port;

/**
 * Outgoing port for encoding and decoding rectangular matrix row chunks
 * transferred between coordinator and worker services.
 */
public interface ChunkCodecPort {
    byte[] encode(double[][] rows, int cols);

    double[][] decode(byte[] payload);
}
