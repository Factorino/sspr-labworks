package ru.ulstu.sspr.application.port;

/**
 * Application entry point with a typed input request and output response.
 *
 * @param <I> input request type
 * @param <O> output response type
 */
@FunctionalInterface
public interface Interactor<I, O> {
    O execute(I request);
}
