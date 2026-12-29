package ru.ulstu.sspr.infrastructure.parallel;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.apache.ignite.Ignite;
import org.apache.ignite.Ignition;
import org.apache.ignite.configuration.DataRegionConfiguration;
import org.apache.ignite.configuration.DataStorageConfiguration;
import org.apache.ignite.configuration.IgniteConfiguration;
import org.apache.ignite.spi.discovery.tcp.TcpDiscoverySpi;
import org.apache.ignite.spi.discovery.tcp.ipfinder.vm.TcpDiscoveryVmIpFinder;

/**
 * Factory configuring lightweight Apache Ignite server and client nodes suitable
 * for Proxmox LXC containers (static TCP discovery, bounded off-heap data region).
 */
public final class IgniteNodeFactory {
    private static final long INITIAL_DATA_REGION_BYTES = 32L * 1024L * 1024L;
    private static final long MAX_DATA_REGION_BYTES = 128L * 1024L * 1024L;
    private static final String WORK_DIR_NAME = "sspr-ignite-work";
    private static final String PROP_TMP_DIR = "java.io.tmpdir";
    private static final String ERR_BLANK_NAME = "nodeName must not be blank";
    private static final String ERR_EMPTY_ADDRESSES = "discoveryAddresses must not be empty";

    private IgniteNodeFactory() {
    }

    public static Ignite startNode(
            String nodeName,
            boolean clientMode,
            List<String> discoveryAddresses
    ) {
        if (nodeName == null || nodeName.isBlank()) {
            throw new IllegalArgumentException(ERR_BLANK_NAME);
        }
        Objects.requireNonNull(discoveryAddresses, ERR_EMPTY_ADDRESSES);
        if (discoveryAddresses.isEmpty()) {
            throw new IllegalArgumentException(ERR_EMPTY_ADDRESSES);
        }

        TcpDiscoveryVmIpFinder ipFinder = new TcpDiscoveryVmIpFinder();
        ipFinder.setAddresses(discoveryAddresses);

        TcpDiscoverySpi discoverySpi = new TcpDiscoverySpi();
        discoverySpi.setIpFinder(ipFinder);

        DataRegionConfiguration defaultRegion = new DataRegionConfiguration();
        defaultRegion.setInitialSize(INITIAL_DATA_REGION_BYTES);
        defaultRegion.setMaxSize(MAX_DATA_REGION_BYTES);

        DataStorageConfiguration storageCfg = new DataStorageConfiguration();
        storageCfg.setDefaultDataRegionConfiguration(defaultRegion);

        IgniteConfiguration cfg = new IgniteConfiguration();
        cfg.setIgniteInstanceName(nodeName);
        cfg.setConsistentId(nodeName);
        cfg.setClientMode(clientMode);
        cfg.setPeerClassLoadingEnabled(true);
        cfg.setWorkDirectory(Path.of(System.getProperty(PROP_TMP_DIR), WORK_DIR_NAME).toString());
        cfg.setDiscoverySpi(discoverySpi);
        cfg.setDataStorageConfiguration(storageCfg);
        cfg.setMetricsLogFrequency(0L);

        return Ignition.start(cfg);
    }
}
