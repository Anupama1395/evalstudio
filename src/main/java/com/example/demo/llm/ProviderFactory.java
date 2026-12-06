package com.example.demo.llm;

public abstract class ProviderFactory {

    public abstract LLMProvider createProvider();

    public static class MockFactory extends ProviderFactory {
        @Override
        public LLMProvider createProvider() {
            return new MockProvider();
        }
    }

    public static class OllamaFactory extends ProviderFactory {
        @Override
        public LLMProvider createProvider() {
            return new OllamaAdapter();
        }
    }
}
