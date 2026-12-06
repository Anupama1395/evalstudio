package com.example.demo.acceptance;

import com.example.demo.inference.OllamaAdapter;
import com.example.demo.inference.OllamaClient;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Calls a real local Ollama server. Excluded from ./gradlew test; run with ./gradlew ollamaTest */
@Tag("ollama")
class OllamaLiveTest {

    @Test
    void realModelAnswersAQuestion() {
        OllamaClient client = OllamaClient.create("http://localhost:11434", 120);
        assertTrue(client.installedModels().contains("llama3.2:3b"), "Run: ollama pull llama3.2:3b");
        String answer = new OllamaAdapter(client, "llama3.2:3b", Map.of("temperature", 0.0, "seed", 42))
            .generate("Which data structure follows LIFO? Reply with one word.");
        assertTrue(answer.toLowerCase().contains("stack"), answer);
    }
}
