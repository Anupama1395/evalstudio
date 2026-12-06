package com.example.demo.inference;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Thin HTTP client for one Ollama server (POST /api/generate, GET /api/tags). */
public class OllamaClient {

    private final RestClient client;
    private final String baseUrl;

    public OllamaClient(RestClient client, String baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public static OllamaClient create(String baseUrl, int readTimeoutSeconds) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(readTimeoutSeconds));
        RestClient rest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        return new OllamaClient(rest, baseUrl);
    }

    public String baseUrl() {
        return baseUrl;
    }

    public Map<?, ?> generate(String model, String prompt, Map<String, Object> options) {
        return client.post()
            .uri("/api/generate")
            .body(Map.of(
                "model", model,
                "prompt", prompt,
                "stream", false,
                "options", options))
            .retrieve()
            .body(Map.class);
    }

    /** Names of the models installed in Ollama, e.g. ["llama3.2:3b"]. */
    public List<String> installedModels() {
        Map<?, ?> body = client.get().uri("/api/tags").retrieve().body(Map.class);
        List<String> names = new ArrayList<>();
        if (body != null && body.get("models") instanceof List<?> models) {
            for (Object m : models) {
                if (m instanceof Map<?, ?> model && model.get("name") instanceof String name) {
                    names.add(name);
                }
            }
        }
        return names;
    }
}
