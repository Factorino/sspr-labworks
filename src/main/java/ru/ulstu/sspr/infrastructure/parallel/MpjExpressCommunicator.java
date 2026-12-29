package ru.ulstu.sspr.infrastructure.parallel;

import java.io.Closeable;

import mpi.MPI;

import ru.ulstu.sspr.application.port.MpiCommunicatorPort;

/**
 * MPJ Express ({@link MPI#COMM_WORLD}) implementation of {@link MpiCommunicatorPort}.
 */
public final class MpjExpressCommunicator implements MpiCommunicatorPort, Closeable {
    private final String[] userArgs;
    private boolean finalized;

    private MpjExpressCommunicator(String[] userArgs) {
        this.userArgs = userArgs;
    }

    @Override
    public void close() {
        if (!finalized) {
            finalized = true;
            MPI.Finalize();
        }
    }

    public static MpjExpressCommunicator init(String[] rawArgs) {
        String[] remainingArgs = MPI.Init(rawArgs);
        return new MpjExpressCommunicator(remainingArgs == null ? new String[0] : remainingArgs);
    }

    public String[] userArgs() {
        return userArgs.clone();
    }

    @Override
    public int rank() {
        return MPI.COMM_WORLD.Rank();
    }

    @Override
    public int size() {
        return MPI.COMM_WORLD.Size();
    }

    @Override
    public String processorName() {
        return MPI.Get_processor_name();
    }

    @Override
    public void barrier() {
        MPI.COMM_WORLD.Barrier();
    }

    @Override
    public void sendInts(int[] data, int offset, int count, int destination, int tag) {
        MPI.COMM_WORLD.Send(data, offset, count, MPI.INT, destination, tag);
    }

    @Override
    public void receiveInts(int[] buffer, int offset, int count, int source, int tag) {
        MPI.COMM_WORLD.Recv(buffer, offset, count, MPI.INT, source, tag);
    }

    @Override
    public void sendDoubles(double[] data, int offset, int count, int destination, int tag) {
        MPI.COMM_WORLD.Send(data, offset, count, MPI.DOUBLE, destination, tag);
    }

    @Override
    public void receiveDoubles(double[] buffer, int offset, int count, int source, int tag) {
        MPI.COMM_WORLD.Recv(buffer, offset, count, MPI.DOUBLE, source, tag);
    }
}
