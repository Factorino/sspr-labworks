package ru.ulstu.sspr.presentation.cli;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import ru.ulstu.sspr.application.dto.IgniteBenchmarkRequest;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Parsed CLI configuration for the Lab 2.6 Apache Ignite application.
 */
public record IgniteCliConfig(
        NodeMode mode,
        String nodeName,
        List<String> discoveryAddresses,
        IgniteBenchmarkRequest request,
        boolean helpRequested
) {
    public static final int DEFAULT_ROWS = 2_000;
    public static final int DEFAULT_COLS = 2_000;
    public static final double DEFAULT_MIN_VALUE = -10_000.0;
    public static final double DEFAULT_MAX_VALUE = 10_000.0;
    public static final long DEFAULT_SEED = 2026L;
    public static final String DEFAULT_NODE_NAME = "ignite-node";
    public static final List<String> DEFAULT_LXC_ADDRESSES = List.of(
            "192.168.20.120:47500..47509",
            "192.168.20.121:47500..47509"
    );
    public static final List<String> DEFAULT_LOCAL_ADDRESSES = List.of("127.0.0.1:47500..47509");

    private static final String FLAG_MODE = "--mode";
    private static final String FLAG_NODE_NAME = "--node-name";
    private static final String FLAG_ADDRESSES = "--addresses";
    private static final String FLAG_ROWS = "--rows";
    private static final String FLAG_COLS = "--cols";
    private static final String FLAG_SIZE = "--size";
    private static final String FLAG_MIN = "--min";
    private static final String FLAG_MAX = "--max";
    private static final String FLAG_FRACTIONAL = "--fractional";
    private static final String FLAG_SEED = "--seed";
    private static final String FLAG_PARTITIONS = "--partitions";
    private static final String FLAG_NO_BASELINE = "--no-baseline";
    private static final String FLAG_HELP = "--help";
    private static final String FLAG_HELP_SHORT = "-h";
    private static final String ADDRESS_DELIMITER = ",";

    private static final String ERR_MISSING_VALUE_FORMAT = "Missing value for argument: %s";
    private static final String ERR_UNKNOWN_ARG_FORMAT = "Unknown argument: %s";
    private static final String ERR_INVALID_NUMBER_FORMAT = "Invalid numeric value for %s: %s";
    private static final String ERR_INVALID_MODE_FORMAT =
            "Unsupported mode '%s'. Expected one of: server, client, embedded";

    public static IgniteCliConfig parse(String[] args) {
        MutableOptions opts = new MutableOptions();

        int index = 0;
        while (index < args.length) {
            index += applyArgument(opts, args, index, args[index]);
        }

        if (opts.helpRequested) {
            return new IgniteCliConfig(opts.mode, opts.nodeName, DEFAULT_LOCAL_ADDRESSES, null, true);
        }

        List<String> defaultAddresses = opts.mode == NodeMode.EMBEDDED
                ? DEFAULT_LOCAL_ADDRESSES
                : DEFAULT_LXC_ADDRESSES;
        List<String> resolvedAddresses = opts.addresses != null ? opts.addresses : defaultAddresses;

        MatrixGenerationSpec spec = new MatrixGenerationSpec(
                opts.rows,
                opts.cols,
                opts.minValue,
                opts.maxValue,
                opts.fractional,
                opts.seed
        );
        IgniteBenchmarkRequest benchmarkRequest = new IgniteBenchmarkRequest(
                spec,
                opts.partitions,
                opts.compareSequential
        );

        return new IgniteCliConfig(opts.mode, opts.nodeName, resolvedAddresses, benchmarkRequest, false);
    }

    private static int applyArgument(MutableOptions opts, String[] args, int index, String arg) {
        return switch (arg) {
            case FLAG_MODE -> {
                opts.mode = parseMode(nextValue(args, index));
                yield 2;
            }
            case FLAG_NODE_NAME -> {
                opts.nodeName = nextValue(args, index);
                yield 2;
            }
            case FLAG_ADDRESSES -> {
                opts.addresses = parseAddresses(nextValue(args, index));
                yield 2;
            }
            case FLAG_ROWS -> {
                opts.rows = parseIntValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_COLS -> {
                opts.cols = parseIntValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_SIZE -> {
                int size = parseIntValue(arg, nextValue(args, index));
                opts.rows = size;
                opts.cols = size;
                yield 2;
            }
            case FLAG_MIN -> {
                opts.minValue = parseDoubleValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_MAX -> {
                opts.maxValue = parseDoubleValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_FRACTIONAL -> {
                opts.fractional = true;
                yield 1;
            }
            case FLAG_SEED -> {
                opts.seed = parseLongValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_PARTITIONS -> {
                opts.partitions = parseIntValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_NO_BASELINE -> {
                opts.compareSequential = false;
                yield 1;
            }
            case FLAG_HELP, FLAG_HELP_SHORT -> {
                opts.helpRequested = true;
                yield 1;
            }
            default -> throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_UNKNOWN_ARG_FORMAT, arg)
            );
        };
    }

    private static NodeMode parseMode(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "server" -> NodeMode.SERVER;
            case "client" -> NodeMode.CLIENT;
            case "embedded" -> NodeMode.EMBEDDED;
            default -> throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_MODE_FORMAT, raw)
            );
        };
    }

    private static List<String> parseAddresses(String raw) {
        List<String> list = Arrays.stream(raw.split(ADDRESS_DELIMITER))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (list.isEmpty()) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_MISSING_VALUE_FORMAT, FLAG_ADDRESSES)
            );
        }
        return list;
    }

    private static String nextValue(String[] args, int flagIndex) {
        if (flagIndex + 1 >= args.length) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_MISSING_VALUE_FORMAT, args[flagIndex])
            );
        }
        return args[flagIndex + 1];
    }

    private static int parseIntValue(String flag, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_NUMBER_FORMAT, flag, raw),
                    e
            );
        }
    }

    private static long parseLongValue(String flag, String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_NUMBER_FORMAT, flag, raw),
                    e
            );
        }
    }

    private static double parseDoubleValue(String flag, String raw) {
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_NUMBER_FORMAT, flag, raw),
                    e
            );
        }
    }

    public enum NodeMode {
        SERVER,
        CLIENT,
        EMBEDDED
    }

    private static final class MutableOptions {
        private NodeMode mode = NodeMode.EMBEDDED;
        private String nodeName = DEFAULT_NODE_NAME;
        private List<String> addresses;
        private int rows = DEFAULT_ROWS;
        private int cols = DEFAULT_COLS;
        private double minValue = DEFAULT_MIN_VALUE;
        private double maxValue = DEFAULT_MAX_VALUE;
        private boolean fractional;
        private long seed = DEFAULT_SEED;
        private int partitions;
        private boolean compareSequential = true;
        private boolean helpRequested;
    }
}
