package com.example.demo.inference;

/**
 * Design pattern: Factory Method.
 * Each concrete factory decides which LLMProvider class to instantiate.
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
        private final String baseUrl;
        private final String model;

        public OllamaFactory(String baseUrl, String model) {
            this.baseUrl = baseUrl;
            this.model = model;
        }

        @Override
        public LLMProvider createProvider() {
            return new OllamaAdapter(OllamaClient.create(baseUrl, model));
        }
    }
}
