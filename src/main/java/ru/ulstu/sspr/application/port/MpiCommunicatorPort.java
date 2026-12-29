package ru.ulstu.sspr.application.port;

/**
 * Outgoing port abstracting point-to-point and collective MPI communication
 * primitives (adapted by MPJ Express in production and in-memory queues in tests).
 */
public interface MpiCommunicatorPort {
    int rank();

    int size();

    String processorName();

    void barrier();

    void sendInts(int[] data, int offset, int count, int destination, int tag);

    void receiveInts(int[] buffer, int offset, int count, int source, int tag);

    void sendDoubles(double[] data, int offset, int count, int destination, int tag);

    void receiveDoubles(double[] buffer, int offset, int count, int source, int tag);
}
