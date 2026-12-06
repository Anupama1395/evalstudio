package com.example.demo.inference;

import com.example.demo.shared.ProviderUnavailableException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** Integration test of the Adapter against a fake Ollama HTTP server (no real Ollama needed). */
class OllamaAdapterTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://ollama");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OllamaClient client = new OllamaClient(builder.build(), "http://ollama");

    @Test
    void convertsOllamaJsonToPlainText() {
        server.expect(requestTo("http://ollama/api/generate"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.model").value("llama3.2:3b"))
            .andExpect(jsonPath("$.stream").value(false))
            .andExpect(jsonPath("$.options.temperature").value(0.0))
            .andRespond(withSuccess("{\"model\":\"llama3.2:3b\",\"response\":\"  Stack \\n\",\"done\":true}",
                MediaType.APPLICATION_JSON));

        String answer = new OllamaAdapter(client, "llama3.2:3b", Map.of("temperature", 0.0)).generate("LIFO?");

        assertEquals("Stack", answer);
        server.verify();
    }

    @Test
    void serverErrorBecomesProviderUnavailable() {
        server.expect(requestTo("http://ollama/api/generate")).andRespond(withServerError());
        assertThrows(ProviderUnavailableException.class,
            () -> new OllamaAdapter(client, "llama3.2:3b", Map.of()).generate("q"));
    }

    @Test
    void listsInstalledModels() {
        server.expect(requestTo("http://ollama/api/tags"))
            .andRespond(withSuccess("{\"models\":[{\"name\":\"llama3.2:3b\"},{\"name\":\"qwen2.5-coder:1.5b\"}]}",
                MediaType.APPLICATION_JSON));
        assertEquals(List.of("llama3.2:3b", "qwen2.5-coder:1.5b"), client.installedModels());
    }
}
