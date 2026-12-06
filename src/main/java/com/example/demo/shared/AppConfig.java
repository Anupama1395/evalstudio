package com.example.demo.shared;

import java.util.List;

/**
 * Design pattern: Singleton (enum-based).
 *
 * The single, process-wide holder of EvalStudio's built-in default settings.
 * Values in application.properties override these defaults (see EvalStudioProperties),
 * but when a property is missing every part of the application falls back to this
 * one instance, so defaults are never duplicated across classes.
 * An enum singleton is thread-safe and cannot be instantiated twice, even via reflection
 * or serialization.
 */
public enum AppConfig {
    INSTANCE;

    public String defaultOllamaUrl() {
        return "http://localhost:11434";
    }

    public List<String> defaultOllamaModels() {
        return List.of("llama3.2:3b", "qwen2.5-coder:1.5b");
    }

    public int defaultOllamaTimeoutSeconds() {
        return 120;
    }

    public double defaultTemperature() {
        return 0.0;
    }

    public int defaultSeed() {
        return 42;
    }

    public int defaultMaxTokens() {
        return 512;
    }

    public int defaultRetryAttempts() {
        return 2;
    }

    public int defaultRetryBackoffMillis() {
        return 500;
    }

    public double defaultPassThreshold() {
        return 0.8;
    }

    public double defaultFailThreshold() {
        return 0.4;
    }

    public String defaultPythonCommand() {
        return "python3";
    }

    public int defaultPythonTimeoutSeconds() {
        return 5;
    }

    public int defaultMaxOutputChars() {
        return 4000;
    }
}
