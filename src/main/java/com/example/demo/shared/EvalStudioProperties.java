package com.example.demo.shared;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the "evalstudio.*" settings in application.properties.
 * Any value that is not set falls back to the AppConfig singleton.
 */
@ConfigurationProperties(prefix = "evalstudio")
public record EvalStudioProperties(Ollama ollama, Verdict verdict, Python python, Judge judge, Parallel parallel,
                                   Boolean seedSamples) {

    public EvalStudioProperties {
        ollama = ollama != null ? ollama : new Ollama(null, null, 0, null, null, 0, 0, 0);
        verdict = verdict != null ? verdict : new Verdict(0, 0);
        python = python != null ? python : new Python(null, 0, 0);
        judge = judge != null ? judge : new Judge(0);
        parallel = parallel != null ? parallel : new Parallel(0);
        seedSamples = seedSamples == null || seedSamples;
    }

    public record Ollama(String baseUrl, List<String> models, int timeoutSeconds,
                         Double temperature, Integer seed, int maxTokens, int retryAttempts,
                         int retryBackoffMillis) {
        public Ollama {
            AppConfig d = AppConfig.INSTANCE;
            baseUrl = isBlank(baseUrl) ? d.defaultOllamaUrl() : baseUrl;
            models = models == null || models.isEmpty() ? d.defaultOllamaModels() : List.copyOf(models);
            timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : d.defaultOllamaTimeoutSeconds();
            temperature = temperature != null ? temperature : d.defaultTemperature();
            seed = seed != null ? seed : d.defaultSeed();
            maxTokens = maxTokens > 0 ? maxTokens : d.defaultMaxTokens();
            retryAttempts = retryAttempts > 0 ? retryAttempts : d.defaultRetryAttempts();
            retryBackoffMillis = retryBackoffMillis > 0 ? retryBackoffMillis : d.defaultRetryBackoffMillis();
        }
    }

    public record Verdict(double passThreshold, double failThreshold) {
        public Verdict {
            AppConfig d = AppConfig.INSTANCE;
            passThreshold = passThreshold > 0 ? passThreshold : d.defaultPassThreshold();
            failThreshold = failThreshold > 0 ? failThreshold : d.defaultFailThreshold();
        }
    }

    public record Python(String command, int timeoutSeconds, int maxOutputChars) {
        public Python {
            AppConfig d = AppConfig.INSTANCE;
            command = isBlank(command) ? d.defaultPythonCommand() : command;
            timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : d.defaultPythonTimeoutSeconds();
            maxOutputChars = maxOutputChars > 0 ? maxOutputChars : d.defaultMaxOutputChars();
        }
    }

    /** LLM-as-judge settings: the most judge calls one run may make (JudgeProxy budget). */
    public record Judge(int maxCallsPerRun) {
        public Judge {
            maxCallsPerRun = maxCallsPerRun > 0 ? maxCallsPerRun : 200;
        }
    }

    /** How many models may answer at the same time when a run or the Playground asks them in parallel. */
    public record Parallel(int maxModels) {
        public Parallel {
            maxModels = maxModels > 0 ? maxModels : 3;
        }
    }

    /** Defaults only; used by unit tests that run without Spring. */
    public static EvalStudioProperties defaults() {
        return new EvalStudioProperties(null, null, null, null, null, null);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
