package com.example.demo.shared;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the "evalstudio.*" settings in application.properties.
 * Missing values fall back to the AppConfig singleton.
 */
@ConfigurationProperties(prefix = "evalstudio")
public record EvalStudioProperties(Ollama ollama, Verdict verdict) {

    public EvalStudioProperties {
        ollama = ollama != null ? ollama : new Ollama(null, null, 0);
        verdict = verdict != null ? verdict : new Verdict(0, 0);
    }

    public record Ollama(String baseUrl, String model, int timeoutSeconds) {
        public Ollama {
            AppConfig d = AppConfig.INSTANCE;
            baseUrl = isBlank(baseUrl) ? d.defaultOllamaUrl() : baseUrl;
            model = isBlank(model) ? d.defaultOllamaModel() : model;
            timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : d.defaultOllamaTimeoutSeconds();
        }
    }

    public record Verdict(double passThreshold, double failThreshold) {
        public Verdict {
            AppConfig d = AppConfig.INSTANCE;
            passThreshold = passThreshold > 0 ? passThreshold : d.defaultPassThreshold();
            failThreshold = failThreshold > 0 ? failThreshold : d.defaultFailThreshold();
        }
    }

    /** Defaults only; used by unit tests that run without Spring. */
    public static EvalStudioProperties defaults() {
        return new EvalStudioProperties(null, null);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
