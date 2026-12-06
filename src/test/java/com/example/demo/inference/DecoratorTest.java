package com.example.demo.inference;

import com.example.demo.inference.decorator.CachingProvider;
import com.example.demo.inference.decorator.LoggingProvider;
import com.example.demo.inference.decorator.RetryingProvider;
import com.example.demo.shared.ProviderUnavailableException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecoratorTest {

    /** Fails the first N calls, then answers. */
    static class FlakyProvider implements LLMProvider {
        final AtomicInteger calls = new AtomicInteger();
        final int failures;

        FlakyProvider(int failures) {
            this.failures = failures;
        }

        @Override public String name() { return "flaky"; }

        @Override
        public String generate(String prompt) {
            if (calls.incrementAndGet() <= failures) throw new ProviderUnavailableException("down", null);
            return "answer to " + prompt;
        }
    }

    @Test
    void retrySucceedsAfterTransientFailure() {
        FlakyProvider flaky = new FlakyProvider(1);
        assertEquals("answer to q", new RetryingProvider(flaky, 3, 0).generate("q"));
        assertEquals(2, flaky.calls.get());
    }

    @Test
    void retryGivesUpAfterMaxAttempts() {
        FlakyProvider flaky = new FlakyProvider(5);
        assertThrows(ProviderUnavailableException.class, () -> new RetryingProvider(flaky, 2, 0).generate("q"));
        assertEquals(2, flaky.calls.get());
    }

    @Test
    void cacheCallsTheModelOncePerPrompt() {
        FlakyProvider model = new FlakyProvider(0);
        LLMProvider cached = new CachingProvider(model, new ResponseCache());
        cached.generate("q");
        cached.generate("q");
        cached.generate("other");
        assertEquals(2, model.calls.get());
    }

    @Test
    void decoratorsStackAndKeepTheName() {
        LLMProvider stacked = new CachingProvider(new RetryingProvider(new LoggingProvider(new MockProvider()), 2, 0),
            new ResponseCache());
        assertEquals("mock", stacked.name());
        assertEquals("Stack", stacked.generate("Which data structure follows LIFO?"));
    }
}
