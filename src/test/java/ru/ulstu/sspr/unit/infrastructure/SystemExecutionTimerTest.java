package ru.ulstu.sspr.unit.infrastructure;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.TimedResult;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemExecutionTimerTest {
    private static final double EPSILON = 1e-9;

    private final SystemExecutionTimer timer = new SystemExecutionTimer();

    @Test
    void measuresSupplierAndRunnableOperations() {
        TimedResult<Integer> supplierResult = timer.measure("sum", () -> 20 + 22);

        assertEquals("sum", supplierResult.label());
        assertEquals(42, supplierResult.value());
        assertTrue(supplierResult.elapsedNanos() >= 0L);
        assertEquals(
                SystemExecutionTimer.nanosToMillis(supplierResult.elapsedNanos()),
                supplierResult.elapsedMillis(),
                EPSILON
        );

        TimedResult<Void> runnableResult = timer.measure("noop", () -> {
            int ignored = 1 + 1;
            assertEquals(2, ignored);
        });
        assertNull(runnableResult.value());
        assertTrue(runnableResult.elapsedNanos() >= 0L);
    }

    @Test
    void rejectsBlankLabelsAndNullActions() {
        assertThrows(IllegalArgumentException.class, () -> timer.measure("   ", () -> 1));
        assertThrows(NullPointerException.class, () -> timer.measure("ok", (Runnable) null));
    }
}
