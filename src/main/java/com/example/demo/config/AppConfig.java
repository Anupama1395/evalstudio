package com.example.demo.config;

public enum AppConfig {
    INSTANCE;

    public String ollamaUrl() {
        return "http://localhost:11434";
    }

    public String modelName() {
        return System.getenv().getOrDefault(
            "OLLAMA_MODEL", "llama3.2");
    }
}
