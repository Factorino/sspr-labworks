package ru.ulstu.sspr.application.port;

/**
 * Application use-case boundary implemented by concrete interactors.
 *
 * @param <I> input request type
 * @param <O> output response type
 */
@FunctionalInterface
public interface Interactor<I, O> {
    O execute(I request);
}
