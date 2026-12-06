package com.example.demo.inference;

import com.example.demo.shared.ProviderUnavailableException;
import java.util.Map;
import org.springframework.web.client.RestClientException;

/**
 * Design pattern: Adapter.
 *
 * Ollama speaks JSON over HTTP (model, prompt, options in; a map with "response" out).
 * The rest of EvalStudio only knows LLMProvider.generate(String). This class converts
 * between the two, so no other class depends on Ollama's API format.
 */
public class OllamaAdapter implements LLMProvider {

    public static final String PREFIX = "ollama:";

    private final OllamaClient client;
    private final String model;
    private final Map<String, Object> options;

    public OllamaAdapter(OllamaClient client, String model, Map<String, Object> options) {
        this.client = client;
        this.model = model;
        this.options = Map.copyOf(options);
    }

    @Override
    public String name() {
        return PREFIX + model;
    }

    @Override
    public String generate(String prompt) {
        Map<?, ?> response;
        try {
            response = client.generate(model, prompt, options);
        } catch (RestClientException e) {
            throw new ProviderUnavailableException(
                "Ollama call failed for model '" + model + "' at " + client.baseUrl() + ": " + e.getMessage(), e);
        }
        if (response == null || !(response.get("response") instanceof String text)) {
            throw new ProviderUnavailableException("Ollama returned an invalid response for model '" + model + "'", null);
        }
        return text.strip();
    }
}
