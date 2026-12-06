package com.example.demo.inference;

import com.example.demo.shared.ProviderUnavailableException;
import java.util.Map;
import org.springframework.web.client.RestClientException;

/**
 * Design pattern: Adapter.
 * Converts Ollama's JSON API into EvalStudio's LLMProvider interface.
 */
public class OllamaAdapter implements LLMProvider {

    private final OllamaClient client;

    public OllamaAdapter(OllamaClient client) {
        this.client = client;
    }

    @Override
    public String generate(String prompt) {
        Map<?, ?> response;
        try {
            response = client.request(prompt);
        } catch (RestClientException e) {
            throw new ProviderUnavailableException(
                "Ollama is not reachable or model '" + client.model() + "' is not installed", e);
        }

        if (response == null || !(response.get("response") instanceof String text)) {
            throw new IllegalStateException("Invalid response from Ollama");
        }
        return text;
    }
}
