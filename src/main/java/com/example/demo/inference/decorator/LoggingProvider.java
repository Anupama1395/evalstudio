package com.example.demo.inference.decorator;

import com.example.demo.inference.LLMProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Logs each model call with its duration and answer length. */
public class LoggingProvider extends ProviderDecorator {

    private static final Logger log = LoggerFactory.getLogger(LoggingProvider.class);

    public LoggingProvider(LLMProvider delegate) {
        super(delegate);
    }

    @Override
    public String generate(String prompt) {
        long start = System.nanoTime();
        try {
            String answer = delegate.generate(prompt);
            log.info("{} answered in {} ms ({} chars)", name(), (System.nanoTime() - start) / 1_000_000,
                answer.length());
            return answer;
        } catch (RuntimeException e) {
            log.warn("{} failed after {} ms: {}", name(), (System.nanoTime() - start) / 1_000_000, e.getMessage());
            throw e;
        }
    }
}
