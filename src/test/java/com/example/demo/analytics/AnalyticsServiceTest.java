package com.example.demo.analytics;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnalyticsServiceTest {

    private final EvaluationRun run = new EvaluationRun(new Dataset("d", null, "d.csv"), "run",
        List.of("mock", "ollama:x"), List.of(1L, 2L), false);
    private final Question algo = new Question("Q1", "algorithms", QuestionType.SHORT_ANSWER, "p", "x", null, null);
    private final Question web = new Question("Q2", "web", QuestionType.SHORT_ANSWER, "p", "y", null, null);

    private ModelResponse response(String model, Question q, Verdict verdict, double score, long latency) {
        return new ModelResponse(run, q, model, "a", latency, null,
            new ScoreResult(score, score, score, "a", null, false), verdict);
    }

    @Test
    void summarizesPerModelAndCategory() {
        RunSummary s = AnalyticsService.summarize(List.of(
            response("mock", algo, Verdict.PASS, 1.0, 10),
            response("mock", web, Verdict.FAIL, 0.0, 30),
            response("ollama:x", algo, Verdict.PASS, 1.0, 100),
            response("ollama:x", web, Verdict.NEEDS_REVIEW, 0.5, 300)));

        ModelSummary mock = s.models().getFirst();
        assertEquals("mock", mock.model());
        assertEquals(50.0, mock.passRate(), 0.001);
        assertEquals(20.0, mock.averageLatencyMs(), 0.001);
        assertEquals(List.of("algorithms", "web"), s.categories());
        assertEquals(100.0, s.categoryPassRate().get("ollama:x").get("algorithms"), 0.001);
        assertEquals(1, s.needsReview());
    }

    @Test
    void humanReviewChangesThePassRate() {
        ModelResponse flagged = response("mock", web, Verdict.NEEDS_REVIEW, 0.45, 10);
        assertEquals(0.0, AnalyticsService.summarize(List.of(flagged)).models().getFirst().passRate());
        flagged.applyReview(Verdict.PASS, "correct, just verbose");
        assertEquals(100.0, AnalyticsService.summarize(List.of(flagged)).models().getFirst().passRate());
    }
}
