package ru.ulstu.sspr.unit.presentation;

import java.util.List;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.presentation.cli.IgniteCliConfig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IgniteCliConfigTest {
    @Test
    void parsesIgniteCliFlagsForClusterAndEmbeddedModes() {
        IgniteCliConfig config = IgniteCliConfig.parse(new String[]{
                "--mode", "client",
                "--node-name", "ct120-client",
                "--addresses", "192.168.20.120:47500..47509,192.168.20.121:47500..47509",
                "--rows", "1500",
                "--cols", "1001",
                "--fractional",
                "--partitions", "4",
                "--seed", "77",
                "--no-baseline"
        });

        assertFalse(config.helpRequested());
        assertEquals(IgniteCliConfig.NodeMode.CLIENT, config.mode());
        assertEquals("ct120-client", config.nodeName());
        assertEquals(
                List.of("192.168.20.120:47500..47509", "192.168.20.121:47500..47509"),
                config.discoveryAddresses()
        );
        assertEquals(1500, config.request().spec().rows());
        assertEquals(1001, config.request().spec().cols());
        assertTrue(config.request().spec().fractional());
        assertEquals(4, config.request().partitions());
        assertEquals(77L, config.request().spec().seed());
        assertFalse(config.request().compareSequential());

        assertTrue(IgniteCliConfig.parse(new String[]{"--help"}).helpRequested());
        assertThrows(IllegalArgumentException.class, () -> IgniteCliConfig.parse(new String[]{"--mode", "invalid"}));
        assertThrows(IllegalArgumentException.class, () -> IgniteCliConfig.parse(new String[]{"--unknown"}));
    }
}
