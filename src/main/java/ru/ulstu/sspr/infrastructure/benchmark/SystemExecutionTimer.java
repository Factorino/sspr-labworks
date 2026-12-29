package ru.ulstu.sspr.infrastructure.benchmark;

import java.util.Objects;
import java.util.function.Supplier;

import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;

/**
 * Monotonic {@link ExecutionTimerPort} implementation backed by {@link System#nanoTime()}.
 */
public final class SystemExecutionTimer implements ExecutionTimerPort {
    private static final double NANOS_PER_MILLISECOND = 1_000_000.0;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private static final String ERR_BLANK_LABEL = "label must not be blank";
    private static final String ERR_NULL_ACTION = "action must not be null";

    public static double nanosToMillis(long nanos) {
        return nanos / NANOS_PER_MILLISECOND;
    }

    public static double nanosToSeconds(long nanos) {
        return nanos / NANOS_PER_SECOND;
    }

    @Override
    public <T> TimedResult<T> measure(String label, Supplier<T> action) {
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException(ERR_BLANK_LABEL);
        }
        Objects.requireNonNull(action, ERR_NULL_ACTION);

        long startNanos = System.nanoTime();
        T value = action.get();
        long elapsedNanos = Math.max(0L, System.nanoTime() - startNanos);

        return new TimedResult<>(label, value, elapsedNanos);
    }
}
