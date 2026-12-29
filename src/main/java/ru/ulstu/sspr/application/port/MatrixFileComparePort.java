package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.application.dto.CompareFilesRequest;
import ru.ulstu.sspr.application.dto.CompareFilesResponse;

/**
 * Outgoing port for streaming row-by-row comparison of two matrix text files.
 */
@FunctionalInterface
public interface MatrixFileComparePort {
    CompareFilesResponse compareRowByRow(
            CompareFilesRequest request,
            RowMatchListener matchListener,
            CompareProgressListener progressListener
    );
}
