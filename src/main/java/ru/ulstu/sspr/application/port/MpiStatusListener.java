package ru.ulstu.sspr.application.port;

/**
 * Callback notified about MPI connection status and data-exchange milestones.
 */
@FunctionalInterface
public interface MpiStatusListener {
    void onStatus(String message);
}
