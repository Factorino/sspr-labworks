package ru.ulstu.sspr.presentation.cli;

import java.util.Locale;

import ru.ulstu.sspr.application.dto.BenchmarkComparisonRequest;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Parsed CLI configuration for the Lab 2.3 Java Concurrency benchmark.
 */
public record ConcurrencyCliConfig(
        BenchmarkComparisonRequest request,
        boolean helpRequested
) {
    public static final int DEFAULT_ROWS = 2_000;
    public static final int DEFAULT_COLS = 2_000;
    public static final double DEFAULT_MIN_VALUE = -10_000.0;
    public static final double DEFAULT_MAX_VALUE = 10_000.0;
    public static final long DEFAULT_SEED = 2026L;
    public static final int DEFAULT_WARMUP_RUNS = 1;

    private static final String FLAG_ROWS = "--rows";
    private static final String FLAG_COLS = "--cols";
    private static final String FLAG_SIZE = "--size";
    private static final String FLAG_MIN = "--min";
    private static final String FLAG_MAX = "--max";
    private static final String FLAG_FRACTIONAL = "--fractional";
    private static final String FLAG_THREADS = "--threads";
    private static final String FLAG_SEED = "--seed";
    private static final String FLAG_WARMUP = "--warmup";
    private static final String FLAG_HELP = "--help";
    private static final String FLAG_HELP_SHORT = "-h";

    private static final String ERR_MISSING_VALUE_FORMAT = "Missing value for argument: %s";
    private static final String ERR_UNKNOWN_ARG_FORMAT = "Unknown argument: %s";
    private static final String ERR_INVALID_NUMBER_FORMAT = "Invalid numeric value for %s: %s";

    public static ConcurrencyCliConfig parse(String[] args) {
        MutableOptions opts = new MutableOptions();

        int index = 0;
        while (index < args.length) {
            String arg = args[index];
            index += applyArgument(opts, args, index, arg);
        }

        if (opts.helpRequested) {
            return new ConcurrencyCliConfig(null, true);
        }

        MatrixGenerationSpec spec = new MatrixGenerationSpec(
                opts.rows,
                opts.cols,
                opts.minValue,
                opts.maxValue,
                opts.fractional,
                opts.seed
        );
        return new ConcurrencyCliConfig(
                new BenchmarkComparisonRequest(spec, opts.threads, opts.warmupRuns),
                false
        );
    }

    private static int applyArgument(MutableOptions opts, String[] args, int index, String arg) {
        return switch (arg) {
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
            case FLAG_THREADS -> {
                opts.threads = parseIntValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_SEED -> {
                opts.seed = parseLongValue(arg, nextValue(args, index));
                yield 2;
            }
            case FLAG_WARMUP -> {
                opts.warmupRuns = parseIntValue(arg, nextValue(args, index));
                yield 2;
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

    private static final class MutableOptions {
        private int rows = DEFAULT_ROWS;
        private int cols = DEFAULT_COLS;
        private double minValue = DEFAULT_MIN_VALUE;
        private double maxValue = DEFAULT_MAX_VALUE;
        private boolean fractional;
        private int threads = Math.max(1, Runtime.getRuntime().availableProcessors());
        private long seed = DEFAULT_SEED;
        private int warmupRuns = DEFAULT_WARMUP_RUNS;
        private boolean helpRequested;
    }
}
