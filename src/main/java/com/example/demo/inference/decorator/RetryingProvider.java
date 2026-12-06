package com.example.demo.inference.decorator;

import com.example.demo.inference.LLMProvider;
import com.example.demo.shared.ProviderUnavailableException;

/** Retries failed calls (e.g. Ollama still loading a model) with a short backoff. */
public class RetryingProvider extends ProviderDecorator {

    private final int maxAttempts;
    private final long backoffMillis;

    public RetryingProvider(LLMProvider delegate, int maxAttempts, long backoffMillis) {
        super(delegate);
        this.maxAttempts = Math.max(1, maxAttempts);
        this.backoffMillis = backoffMillis;
    }

    @Override
    public String generate(String prompt) {
        ProviderUnavailableException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return delegate.generate(prompt);
            } catch (ProviderUnavailableException e) {
                last = e;
                if (attempt < maxAttempts) sleep(backoffMillis * attempt);
            }
        }
        throw last;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
