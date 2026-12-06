package com.example.demo.llm;

import com.example.demo.config.AppConfig;
import org.springframework.web.client.RestClient;
import java.util.Map;

public class OllamaClient {

    private final RestClient client = RestClient.builder()
        .baseUrl(AppConfig.INSTANCE.ollamaUrl())
        .build();

    public Map<?, ?> request(String prompt) {
        return client.post()
            .uri("/api/generate")
            .body(Map.of(
                "model", AppConfig.INSTANCE.modelName(),
                "prompt", prompt,
                "stream", false
            ))
            .retrieve()
            .body(Map.class);
    }
}
