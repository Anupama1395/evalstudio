package com.example.demo.evaluation.playground;

import com.example.demo.evaluation.ModelRunner;
import com.example.demo.evaluation.Verdict;
import com.example.demo.evaluation.VerdictPolicy;
import com.example.demo.evaluation.scoring.ShortAnswerScorer;
import com.example.demo.inference.OllamaClient;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.inference.ResponseCache;
import com.example.demo.shared.EvalStudioException;
import com.example.demo.shared.EvalStudioProperties;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;

class PlaygroundServiceTest {

    /** Ollama that is not running, so only the mock model is available. */
    static class OfflineOllama extends OllamaClient {
        OfflineOllama() { super(RestClient.create(), "http://offline"); }
        @Override public List<String> installedModels() { throw new IllegalStateException("connection refused"); }
    }

    private final ModelRunner runner = new ModelRunner(EvalStudioProperties.defaults());
    private final PlaygroundService playground = new PlaygroundService(
        new ProviderRegistry(new OfflineOllama(), new ResponseCache(), EvalStudioProperties.defaults()),
        new ShortAnswerScorer(), new VerdictPolicy(EvalStudioProperties.defaults()), runner);

    @AfterEach
    void stop() {
        runner.shutdown();
    }

    @Test
    void inParallel_theAnswersStillComeBackInTheChosenOrder() {
        PlaygroundService.Result result = playground.ask("Which data structure works in LIFO order?", "Stack",
            List.of("ollama:llama3.2:3b", "mock"), true);

        assertTrue(result.parallel());
        assertEquals(List.of("ollama:llama3.2:3b", "mock"),
            result.answers().stream().map(PlaygroundService.Answer::model).toList());
        assertTrue(result.answers().get(0).failed());
        assertEquals(Verdict.PASS, result.answers().get(1).verdict());
        assertTrue(result.totalMs() >= 0);
    }

    @Test
    void givenAnExpectedAnswer_theAnswerIsScored() {
        PlaygroundService.Result result = playground.ask("Which data structure works in LIFO order?", "Stack", List.of("mock"));

        PlaygroundService.Answer answer = result.answers().getFirst();
        assertFalse(answer.failed());
        assertTrue(answer.text().contains("Stack"));
        assertEquals(Verdict.PASS, answer.verdict());
        assertEquals(100, answer.scorePercent());
        assertTrue(result.scored());
    }

    @Test
    void withoutAnExpectedAnswer_nothingIsScored() {
        PlaygroundService.Result result = playground.ask("Explain the Observer pattern", "  ", List.of("mock"));
        assertFalse(result.scored());
        assertNull(result.answers().getFirst().score());
        assertNull(result.best());
    }

    @Test
    void anUnavailableModelGivesAnErrorCardButTheOthersStillAnswer() {
        PlaygroundService.Result result = playground.ask("Which data structure works in LIFO order?", "Stack",
            List.of("mock", "ollama:llama3.2:3b"));

        assertEquals(2, result.answers().size());
        assertFalse(result.answers().get(0).failed());
        assertTrue(result.answers().get(1).failed());
        assertNull(result.fastest(), "a fastest badge needs two successful answers");
        assertNull(result.best());
    }

    @Test
    void invalidInputIsRejected() {
        assertThrows(EvalStudioException.class, () -> playground.ask(" ", "", List.of("mock")));
        assertThrows(EvalStudioException.class, () -> playground.ask("hi", "", List.of()));
        assertThrows(EvalStudioException.class, () -> playground.ask("x".repeat(PlaygroundService.MAX_PROMPT + 1), "", List.of("mock")));
        assertThrows(EvalStudioException.class, () -> playground.ask("hi", "", List.of("a", "b", "c", "d", "e", "f", "g")));
    }
}
