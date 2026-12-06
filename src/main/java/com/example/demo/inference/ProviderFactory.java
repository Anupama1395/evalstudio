package com.example.demo.inference;

import java.util.Map;

/**
 * Design pattern: Factory Method.
 *
 * createProvider() is the factory method. Each subclass decides which concrete
 * LLMProvider to build and how to configure it; callers only see ProviderFactory.
 * Adding a new vendor means adding a new subclass, not editing existing code.
 */
public abstract class ProviderFactory {

    public abstract LLMProvider createProvider();

    public static class MockFactory extends ProviderFactory {
        @Override
        public LLMProvider createProvider() {
            return new MockProvider();
        }
    }

    public static class OllamaFactory extends ProviderFactory {
        private final OllamaClient client;
        private final String model;
        private final Map<String, Object> options;

        public OllamaFactory(OllamaClient client, String model, Map<String, Object> options) {
            this.client = client;
            this.model = model;
            this.options = options;
        }

        @Override
        public LLMProvider createProvider() {
            return new OllamaAdapter(client, model, options);
        }
    }
}
