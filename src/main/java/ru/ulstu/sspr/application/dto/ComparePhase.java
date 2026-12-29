package ru.ulstu.sspr.application.dto;

/**
 * Current stage of streaming row-by-row matrix file comparison.
 */
public enum ComparePhase {
    INDEXING_FIRST,
    COMPARING_SECOND
}
