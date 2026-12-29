package ru.ulstu.sspr.unit.infrastructure;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.parallel.ForkJoinMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.parallel.ThreadPoolMatrixRowSorter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParallelRowSortersTest {
    private final MatrixGenerator generator = new MatrixGenerator();
    private final MatrixRowSortService sortService = new MatrixRowSortService();
    private final SequentialMatrixRowSorter sequentialSorter = new SequentialMatrixRowSorter(sortService);

    @Test
    void threadPoolAndForkJoinMatchSequentialResultExactlyOnLargeMatrices() {
        Matrix source = generator.generate(new MatrixGenerationSpec(1_500, 16, -200, 200, false, 2026L));

        try (ThreadPoolMatrixRowSorter poolSorter = new ThreadPoolMatrixRowSorter(sortService, 4);
             ForkJoinMatrixRowSorter forkJoinSorter = new ForkJoinMatrixRowSorter(sortService, 4)) {
            Matrix expected = sequentialSorter.sortRows(source.copy());
            Matrix poolSorted = poolSorter.sortRows(source.copy());
            Matrix forkJoinSorted = forkJoinSorter.sortRows(source.copy());

            assertTrue(sortService.isSortedByFirstElement(poolSorted));
            assertTrue(sortService.isSortedByFirstElement(forkJoinSorted));
            assertEquals(expected, poolSorted);
            assertEquals(expected, forkJoinSorted);
        }
    }

    @Test
    void preservesStabilityForDuplicateKeysAndFractionalValues() {
        Matrix source = generator.generate(new MatrixGenerationSpec(1_200, 8, -5.0, 5.0, true, 77L));

        try (ThreadPoolMatrixRowSorter poolSorter = new ThreadPoolMatrixRowSorter(sortService, 3);
             ForkJoinMatrixRowSorter forkJoinSorter = new ForkJoinMatrixRowSorter(sortService, 3)) {
            Matrix expected = sequentialSorter.sortRows(source.copy());
            Matrix poolSorted = poolSorter.sortRows(source.copy());
            Matrix forkJoinSorted = forkJoinSorter.sortRows(source.copy());

            assertEquals(expected, poolSorted);
            assertEquals(expected, forkJoinSorted);
        }
    }

    @Test
    void handlesSmallMatricesSingleRowAndRejectsInvalidArguments() {
        Matrix singleRow = new IntMatrix(new int[][]{{7, 8, 9}});
        try (ThreadPoolMatrixRowSorter poolSorter = new ThreadPoolMatrixRowSorter(sortService, 2);
             ForkJoinMatrixRowSorter forkJoinSorter = new ForkJoinMatrixRowSorter(sortService, 2)) {
            assertEquals(singleRow, poolSorter.sortRows(singleRow));
            assertEquals(singleRow, forkJoinSorter.sortRows(singleRow));
            assertThrows(IllegalArgumentException.class, () -> poolSorter.sortRows(null));
            assertThrows(IllegalArgumentException.class, () -> forkJoinSorter.sortRows(null));
        }

        assertThrows(IllegalArgumentException.class, () -> new ThreadPoolMatrixRowSorter(sortService, 0));
        assertThrows(IllegalArgumentException.class, () -> new ForkJoinMatrixRowSorter(sortService, 0));
    }
}
