package com.example.demo.inference;

import com.example.demo.inference.decorator.CachingProvider;
import com.example.demo.inference.decorator.LoggingProvider;
import com.example.demo.inference.decorator.RetryingProvider;
import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.UnsupportedProviderException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Knows every model EvalStudio can use, picks the right ProviderFactory for a name,
 * and wraps the result in decorators. Replaced the hardcoded switch statement (R3).
 */
@Component
public class ProviderRegistry {

    private final OllamaClient ollama;
    private final ResponseCache cache;
    private final EvalStudioProperties.Ollama settings;

    public ProviderRegistry(OllamaClient ollama, ResponseCache cache, EvalStudioProperties properties) {
        this.ollama = ollama;
        this.cache = cache;
        this.settings = properties.ollama();
    }

    /** Builds a ready-to-use provider: [cache ->] retry -> logging -> real model. */
    public LLMProvider create(String name, boolean useCache) {
        LLMProvider provider = factoryFor(resolve(name)).createProvider();
        provider = new LoggingProvider(provider);
        provider = new RetryingProvider(provider, settings.retryAttempts(), settings.retryBackoffMillis());
        if (useCache) {
            provider = new CachingProvider(provider, cache);
        }
        return provider;
    }

    /** Accepts short aliases: "ollama" means the first configured Ollama model. */
    public String resolve(String name) {
        if (name == null || name.isBlank()) throw new UnsupportedProviderException(String.valueOf(name));
        String trimmed = name.strip();
        if (trimmed.equals("ollama")) return OllamaAdapter.PREFIX + settings.models().getFirst();
        if (trimmed.equals(MockProvider.NAME) || isOllamaName(trimmed)) return trimmed;
        throw new UnsupportedProviderException(trimmed);
    }

    private ProviderFactory factoryFor(String name) {
        if (name.equals(MockProvider.NAME)) {
            return new ProviderFactory.MockFactory();
        }
        String model = name.substring(OllamaAdapter.PREFIX.length());
        return new ProviderFactory.OllamaFactory(ollama, model, Map.of(
            "temperature", settings.temperature(),
            "seed", settings.seed(),
            "num_predict", settings.maxTokens()));
    }

    /** All selectable models with live availability, for the UI. */
    public List<ProviderInfo> providers() {
        List<ProviderInfo> result = new ArrayList<>();
        result.add(new ProviderInfo(MockProvider.NAME, "Mock model", "Simulation", true,
            "Deterministic answers for the sample datasets; no LLM needed"));

        List<String> installed = installedOllamaModels();
        Set<String> models = new LinkedHashSet<>(settings.models());
        if (installed != null) models.addAll(installed);

        for (String model : models) {
            boolean available = installed != null && installed.contains(model);
            String detail = installed == null
                ? "Ollama is not running at " + ollama.baseUrl()
                : available ? "Installed in Ollama" : "Not installed. Run: ollama pull " + model;
            result.add(new ProviderInfo(OllamaAdapter.PREFIX + model, model, "Local Ollama", available, detail));
        }
        return result;
    }

    public boolean isAvailable(String name) {
        String resolved = resolve(name);
        if (resolved.equals(MockProvider.NAME)) return true;
        List<String> installed = installedOllamaModels();
        return installed != null && installed.contains(resolved.substring(OllamaAdapter.PREFIX.length()));
    }

    public boolean ollamaRunning() {
        return installedOllamaModels() != null;
    }

    /** null when Ollama is not reachable. */
    private List<String> installedOllamaModels() {
        try {
            return ollama.installedModels();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean isOllamaName(String name) {
        return name.startsWith(OllamaAdapter.PREFIX) && name.length() > OllamaAdapter.PREFIX.length();
    }
}
