package com.example.demo.inference;

import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.UnsupportedProviderException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Looks up the factory for a provider name; replaces the old hardcoded switch. */
@Component
public class ProviderRegistry {

    private final Map<String, ProviderFactory> factories = new LinkedHashMap<>();

    public ProviderRegistry(EvalStudioProperties properties) {
        factories.put("mock", new ProviderFactory.MockFactory());
        factories.put("ollama", new ProviderFactory.OllamaFactory(
            properties.ollama().baseUrl(), properties.ollama().model()));
    }

    public LLMProvider create(String name) {
        ProviderFactory factory = factories.get(name);
        if (factory == null) {
            throw new UnsupportedProviderException(name);
        }
        return factory.createProvider();
    }

    public Set<String> names() {
        return factories.keySet();
    }
}
