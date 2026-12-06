package com.example.demo.web;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResponseFilterTest {

    private final EvaluationRun run = new EvaluationRun(new Dataset("d", null, "d.csv"), "r",
        List.of("mock", "ollama:x"), List.of(1L), false);
    private final Question q = new Question("Q1", "web", QuestionType.SHORT_ANSWER, "p", "x", null, null);
    private final List<ModelResponse> all = List.of(
        new ModelResponse(run, q, "mock", "x", 1, null, new ScoreResult(1, 1, 1, "x", null, false), Verdict.PASS),
        new ModelResponse(run, q, "ollama:x", "y", 1, null, new ScoreResult(0, 0, 0, "y", null, false), Verdict.FAIL));

    @Test
    void emptyFilterKeepsEverything() {
        assertEquals(2, new ResponseFilter(null, null, "").apply(all).size());
    }

    @Test
    void filtersCombine() {
        assertEquals(1, new ResponseFilter("mock", Verdict.PASS, "web").apply(all).size());
        assertEquals(0, new ResponseFilter("mock", Verdict.FAIL, null).apply(all).size());
    }
}
