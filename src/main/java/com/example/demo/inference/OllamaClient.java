package com.example.demo.inference;

import java.util.Map;
import org.springframework.web.client.RestClient;

/** Thin HTTP client for the Ollama REST API. */
public class OllamaClient {

    private final RestClient client;
    private final String model;

    public OllamaClient(RestClient client, String model) {
        this.client = client;
        this.model = model;
    }

    public static OllamaClient create(String baseUrl, String model) {
        return new OllamaClient(RestClient.builder().baseUrl(baseUrl).build(), model);
    }

    public String model() {
        return model;
    }

    public Map<?, ?> request(String prompt) {
        return client.post()
            .uri("/api/generate")
            .body(Map.of(
                "model", model,
                "prompt", prompt,
                "stream", false
            ))
            .retrieve()
            .body(Map.class);
    }
}
