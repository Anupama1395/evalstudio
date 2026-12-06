package com.example.demo.inference.decorator;

import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.ResponseCache;

/** Returns a stored answer for a prompt the same model has already answered. */
public class CachingProvider extends ProviderDecorator {

    private final ResponseCache cache;

    public CachingProvider(LLMProvider delegate, ResponseCache cache) {
        super(delegate);
        this.cache = cache;
    }

    @Override
    public String generate(String prompt) {
        String cached = cache.get(name(), prompt);
        if (cached != null) return cached;
        String answer = delegate.generate(prompt);
        cache.put(name(), prompt, answer);
        return answer;
    }
}
