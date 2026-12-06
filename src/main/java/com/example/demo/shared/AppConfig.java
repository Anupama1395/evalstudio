package com.example.demo.shared;

/**
 * Design pattern: Singleton (enum-based).
 *
 * The single, process-wide holder of EvalStudio's built-in default settings.
 * Values in application.properties override these defaults (see EvalStudioProperties),
 * but when a property is missing every part of the application falls back to the
 * same instance, so defaults are never duplicated across classes.
 */
public enum AppConfig {
    INSTANCE;

    public String defaultOllamaUrl() {
        return "http://localhost:11434";
    }

    public String defaultOllamaModel() {
        return "llama3.2:3b";
    }

    public int defaultOllamaTimeoutSeconds() {
        return 120;
    }

    public double defaultPassThreshold() {
        return 0.8;
    }

    public double defaultFailThreshold() {
        return 0.4;
    }
}
