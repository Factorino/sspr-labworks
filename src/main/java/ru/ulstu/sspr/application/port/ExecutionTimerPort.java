package ru.ulstu.sspr.application.port;

import java.util.Objects;
import java.util.function.Supplier;

import ru.ulstu.sspr.application.dto.TimedResult;

/**
 * Outgoing port for measuring operation execution time.
 */
@FunctionalInterface
public interface ExecutionTimerPort {
    <T> TimedResult<T> measure(String label, Supplier<T> action);

    default TimedResult<Void> measure(String label, Runnable action) {
        Objects.requireNonNull(action);
        return measure(label, () -> {
            action.run();
            return null;
        });
    }
}
