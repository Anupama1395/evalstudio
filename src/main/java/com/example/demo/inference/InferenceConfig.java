package com.example.demo.inference;

import com.example.demo.shared.EvalStudioProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InferenceConfig {

    @Bean
    public OllamaClient ollamaClient(EvalStudioProperties properties) {
        return OllamaClient.create(properties.ollama().baseUrl(), properties.ollama().timeoutSeconds());
    }
}
