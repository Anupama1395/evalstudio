package com.example.demo.inference;

import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.UnsupportedProviderException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;

class ProviderRegistryTest {

    static class FakeOllama extends OllamaClient {
        private final List<String> installed;

        FakeOllama(List<String> installed) {
            super(RestClient.create(), "http://fake");
            this.installed = installed;
        }

        @Override
        public List<String> installedModels() {
            if (installed == null) throw new IllegalStateException("connection refused");
            return installed;
        }
    }

    private ProviderRegistry registry(List<String> installed) {
        return new ProviderRegistry(new FakeOllama(installed), new ResponseCache(), EvalStudioProperties.defaults());
    }

    @Test
    void aliasResolvesToFirstConfiguredModel() {
        assertEquals("ollama:llama3.2:3b", registry(List.of()).resolve("ollama"));
    }

    @Test
    void unknownProviderIsRejected() {
        assertThrows(UnsupportedProviderException.class, () -> registry(List.of()).resolve("invalid"));
    }

    @Test
    void createsMockThroughFactory() {
        assertEquals("mock", registry(List.of()).create("mock", false).name());
    }

    @Test
    void availabilityFollowsInstalledModels() {
        ProviderRegistry r = registry(List.of("llama3.2:3b"));
        assertTrue(r.isAvailable("ollama:llama3.2:3b"));
        assertFalse(r.isAvailable("ollama:qwen2.5-coder:1.5b"));
    }

    @Test
    void ollamaDownMarksModelsUnavailable() {
        List<ProviderInfo> providers = registry(null).providers();
        assertTrue(providers.getFirst().available());
        assertTrue(providers.stream().skip(1).noneMatch(ProviderInfo::available));
        assertTrue(providers.get(1).detail().contains("not running"));
    }
}
