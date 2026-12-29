package ru.ulstu.sspr.domain.service;

import java.util.Objects;
import java.util.SplittableRandom;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Deterministic single-threaded generator for large numeric matrices supporting
 * compact integer ({@link IntMatrix}) and fractional ({@link DoubleMatrix}) modes.
 */
public final class MatrixGenerator {
    private static final double FRACTIONAL_SCALE = 100.0;
    private static final double HALF_FACTOR = 0.5;
    private static final double TWO_FACTOR = 2.0;
    private static final double POSITIVE_ZERO = 0.0;

    private static final String ERR_NULL_SPEC = "spec must not be null";

    public static boolean fitsInIntRange(MatrixGenerationSpec spec) {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);
        if (spec.fractional()) {
            return false;
        }
        double ceilMin = Math.ceil(spec.minValue());
        double floorMax = Math.floor(spec.maxValue());
        return ceilMin >= Integer.MIN_VALUE && floorMax <= Integer.MAX_VALUE;
    }

    public static void fillIntSlice(
            SplittableRandom rng,
            int[] buffer,
            int count,
            MatrixGenerationSpec spec
    ) {
        long minInt = (long) Math.ceil(spec.minValue());
        long maxInt = (long) Math.floor(spec.maxValue());
        if (minInt == maxInt) {
            int constantValue = (int) minInt;
            for (int j = 0; j < count; j++) {
                buffer[j] = constantValue;
            }
            return;
        }

        long span = maxInt - minInt + 1L;
        for (int j = 0; j < count; j++) {
            buffer[j] = (int) (minInt + rng.nextLong(span));
        }
    }

    public static void fillWideIntegralSlice(
            SplittableRandom rng,
            double[] buffer,
            int count,
            MatrixGenerationSpec spec
    ) {
        double ceilMin = Math.ceil(spec.minValue());
        double floorMax = Math.floor(spec.maxValue());
        for (int j = 0; j < count; j++) {
            double raw = nextDoubleInRange(rng, ceilMin, floorMax);
            double rounded = Math.rint(raw);
            if (Double.compare(rounded, ceilMin) < 0) {
                rounded = ceilMin;
            } else if (Double.compare(rounded, floorMax) > 0) {
                rounded = floorMax;
            }
            buffer[j] = normalizeZero(rounded);
        }
    }

    public static void fillFractionalSlice(
            SplittableRandom rng,
            double[] buffer,
            int count,
            MatrixGenerationSpec spec
    ) {
        double minValue = spec.minValue();
        double maxValue = spec.maxValue();
        for (int j = 0; j < count; j++) {
            buffer[j] = generateFractionalValue(rng, minValue, maxValue);
        }
    }

    private static IntMatrix generateIntMatrix(
            MatrixGenerationSpec spec,
            SplittableRandom rng,
            GenerationProgressListener progressListener
    ) {
        int rows = spec.rows();
        int cols = spec.cols();
        return IntMatrix.build(rows, cols, (rowIndex, rowBuffer) -> {
            fillIntSlice(rng, rowBuffer, cols, spec);
            notifyProgress(progressListener, rowIndex + 1, rows);
        });
    }

    private static DoubleMatrix generateWideIntegralMatrix(
            MatrixGenerationSpec spec,
            SplittableRandom rng,
            GenerationProgressListener progressListener
    ) {
        int rows = spec.rows();
        int cols = spec.cols();
        return DoubleMatrix.build(rows, cols, false, (rowIndex, rowBuffer) -> {
            fillWideIntegralSlice(rng, rowBuffer, cols, spec);
            notifyProgress(progressListener, rowIndex + 1, rows);
        });
    }

    private static DoubleMatrix generateFractionalMatrix(
            MatrixGenerationSpec spec,
            SplittableRandom rng,
            GenerationProgressListener progressListener
    ) {
        int rows = spec.rows();
        int cols = spec.cols();
        return DoubleMatrix.build(rows, cols, true, (rowIndex, rowBuffer) -> {
            fillFractionalSlice(rng, rowBuffer, cols, spec);
            notifyProgress(progressListener, rowIndex + 1, rows);
        });
    }

    private static double generateFractionalValue(SplittableRandom rng, double minValue, double maxValue) {
        if (Double.compare(minValue, maxValue) == 0) {
            return normalizeZero(minValue);
        }

        double raw = nextDoubleInRange(rng, minValue, maxValue);
        double scaled = raw * FRACTIONAL_SCALE;
        if (Double.isFinite(scaled)) {
            double rounded = Math.rint(scaled) / FRACTIONAL_SCALE;
            if (Double.isFinite(rounded)
                    && Double.compare(rounded, minValue) >= 0
                    && Double.compare(rounded, maxValue) <= 0) {
                return normalizeZero(rounded);
            }
        }

        return normalizeZero(raw);
    }

    private static double nextDoubleInRange(SplittableRandom rng, double minValue, double maxValue) {
        double span = maxValue - minValue;
        if (Double.isFinite(span)) {
            return minValue + rng.nextDouble() * span;
        }

        double halfMin = minValue * HALF_FACTOR;
        double halfSpan = maxValue * HALF_FACTOR - halfMin;
        return (halfMin + rng.nextDouble() * halfSpan) * TWO_FACTOR;
    }

    private static double normalizeZero(double value) {
        return value + POSITIVE_ZERO;
    }

    private static void notifyProgress(
            GenerationProgressListener progressListener,
            int completedRows,
            int totalRows
    ) {
        if (progressListener != null) {
            progressListener.onProgress(completedRows, totalRows);
        }
    }

    public Matrix generate(MatrixGenerationSpec spec) {
        return generate(spec, null);
    }

    public Matrix generate(MatrixGenerationSpec spec, GenerationProgressListener progressListener) {
        Objects.requireNonNull(spec, ERR_NULL_SPEC);

        SplittableRandom rng = new SplittableRandom(spec.seed());

        if (!spec.fractional()) {
            if (fitsInIntRange(spec)) {
                return generateIntMatrix(spec, rng, progressListener);
            }
            return generateWideIntegralMatrix(spec, rng, progressListener);
        }

        return generateFractionalMatrix(spec, rng, progressListener);
    }
}
