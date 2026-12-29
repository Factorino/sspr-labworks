package ru.ulstu.sspr.application.port;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Outgoing port for sorting matrix rows by ascending first elements (Variant 20).
 * Implementations cover sequential, Java Concurrency, MPI, Spring Boot, and Apache Ignite execution.
 */
public interface MatrixRowSortPort {
    String algorithmName();

    Matrix sortRows(Matrix matrix);
}
