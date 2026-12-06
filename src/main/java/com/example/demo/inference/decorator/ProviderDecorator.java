package com.example.demo.inference.decorator;

import com.example.demo.inference.LLMProvider;

/**
 * Design pattern: Decorator.
 *
 * A decorator is itself an LLMProvider and wraps another LLMProvider. Decorators can be
 * stacked (cache -> retry -> logging -> real model) to add behavior without changing
 * MockProvider or OllamaAdapter, and without subclassing every combination.
 */
public abstract class ProviderDecorator implements LLMProvider {

    protected final LLMProvider delegate;

    protected ProviderDecorator(LLMProvider delegate) {
        this.delegate = delegate;
    }

    @Override
    public String name() {
        return delegate.name();
    }
}
