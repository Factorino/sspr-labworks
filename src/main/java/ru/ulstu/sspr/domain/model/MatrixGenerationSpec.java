package ru.ulstu.sspr.domain.model;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Validated parameters for automatic matrix generation across Part 2 labs.
 */
public record MatrixGenerationSpec(
        int rows,
        int cols,
        double minValue,
        double maxValue,
        boolean fractional,
        long seed
) {
    private static final String ERR_NON_POSITIVE_DIMENSIONS = "Matrix dimensions must be positive";
    private static final String ERR_NON_FINITE_BOUNDS = "Generation bounds must be finite numbers";
    private static final String ERR_INVALID_RANGE_FORMAT =
            "Minimum value (%s) must not exceed maximum value (%s)";
    private static final String ERR_NO_INTEGERS_IN_RANGE_FORMAT =
            "No integer values exist in range [%s, %s]";

    public MatrixGenerationSpec {
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_DIMENSIONS);
        }
        if (!Double.isFinite(minValue) || !Double.isFinite(maxValue)) {
            throw new IllegalArgumentException(ERR_NON_FINITE_BOUNDS);
        }
        if (Double.compare(minValue, maxValue) > 0) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_INVALID_RANGE_FORMAT, minValue, maxValue)
            );
        }
        if (!fractional && Math.ceil(minValue) > Math.floor(maxValue)) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_NO_INTEGERS_IN_RANGE_FORMAT, minValue, maxValue)
            );
        }
    }

    public static MatrixGenerationSpec of(
            int rows,
            int cols,
            double minValue,
            double maxValue,
            boolean fractional
    ) {
        return new MatrixGenerationSpec(
                rows,
                cols,
                minValue,
                maxValue,
                fractional,
                ThreadLocalRandom.current().nextLong()
        );
    }

    public static MatrixGenerationSpec square(
            int size,
            double minValue,
            double maxValue,
            boolean fractional,
            long seed
    ) {
        return new MatrixGenerationSpec(size, size, minValue, maxValue, fractional, seed);
    }

    public long elementCount() {
        return (long) rows * cols;
    }
}
