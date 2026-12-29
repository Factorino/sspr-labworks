package ru.ulstu.sspr.unit.presentation;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.MpiSortRequest;
import ru.ulstu.sspr.presentation.cli.MpiCliConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MpiConsoleRunnerTest {
    @Test
    void parsesMpiCliArgumentsAndRejectsInvalidFlags() {
        MpiCliConfig config = MpiCliConfig.parse(new String[]{
                "--rows", "1500",
                "--cols", "1001",
                "--min", "-20",
                "--max", "20",
                "--fractional",
                "--seed", "123",
                "--no-baseline"
        });

        assertFalse(config.helpRequested());
        MpiSortRequest request = config.request();
        assertEquals(1500, request.spec().rows());
        assertEquals(1001, request.spec().cols());
        assertTrue(request.spec().fractional());
        assertEquals(123L, request.spec().seed());
        assertFalse(request.compareSequential());

        assertTrue(MpiCliConfig.parse(new String[]{"-h"}).helpRequested());
        assertThrows(IllegalArgumentException.class, () -> MpiCliConfig.parse(new String[]{"--bad"}));
        assertThrows(IllegalArgumentException.class, () -> MpiCliConfig.parse(new String[]{"--size"}));
        assertThrows(IllegalArgumentException.class, () -> MpiCliConfig.parse(new String[]{"--rows", "nan"}));
    }
}
