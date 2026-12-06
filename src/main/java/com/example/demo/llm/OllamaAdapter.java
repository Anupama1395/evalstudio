package com.example.demo.llm;

import java.util.Map;

public class OllamaAdapter implements LLMProvider {

    private final OllamaClient client = new OllamaClient();

    @Override
    public String generate(String prompt) {
        Map<?, ?> response = client.request(prompt);

        if (response == null ||
            !(response.get("response") instanceof String text)) {
            throw new IllegalStateException(
                "Invalid response from Ollama");
        }

        return text;
    }
}
