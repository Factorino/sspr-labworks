package ru.ulstu.sspr.unit.infrastructure;

import java.io.Closeable;
import java.io.IOException;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.application.dto.GenerateMatrixResponse;
import ru.ulstu.sspr.application.dto.MatrixStorageMode;
import ru.ulstu.sspr.application.interactor.CreateLargeMatrixInteractor;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.storage.AdaptiveMatrixFactory;
import ru.ulstu.sspr.infrastructure.storage.PagedFileMatrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdaptiveMatrixFactoryTest {
    @Test
    void selectsInMemoryOrDiskPagedStorageBasedOnElementThreshold() throws IOException {
        AdaptiveMatrixFactory factory = new AdaptiveMatrixFactory(new MatrixGenerator(), 100L);
        CreateLargeMatrixInteractor interactor = new CreateLargeMatrixInteractor(
                factory,
                new SystemExecutionTimer()
        );

        MatrixGenerationSpec smallSpec = new MatrixGenerationSpec(10, 10, -5, 5, false, 1L);
        GenerateMatrixResponse smallResponse = interactor.execute(smallSpec);
        assertEquals(MatrixStorageMode.IN_MEMORY, smallResponse.storageMode());
        assertInstanceOf(IntMatrix.class, smallResponse.matrix());
        assertTrue(smallResponse.elapsedNanos() >= 0L);

        MatrixGenerationSpec largeSpec = new MatrixGenerationSpec(11, 10, -5, 5, false, 2L);
        GenerateMatrixResponse largeResponse = interactor.execute(largeSpec);
        try {
            assertEquals(MatrixStorageMode.DISK_PAGED, largeResponse.storageMode());
            assertInstanceOf(PagedFileMatrix.class, largeResponse.matrix());
            assertEquals(11, largeResponse.matrix().rows());
            assertEquals(10, largeResponse.matrix().cols());
        } finally {
            if (largeResponse.matrix() instanceof Closeable closeable) {
                closeable.close();
            }
        }
    }
}
