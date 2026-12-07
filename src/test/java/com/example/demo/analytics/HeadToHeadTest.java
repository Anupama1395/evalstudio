package com.example.demo.analytics;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.*;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeadToHeadTest {

    private final EvaluationRun run = new EvaluationRun(new Dataset("d", null, "d.csv"), "run",
        List.of("mock", "ollama:x"), List.of(1L, 2L, 3L), false);
    private final Question q1 = question(1L, "Q1", "algorithms");
    private final Question q2 = question(2L, "Q2", "algorithms");
    private final Question q3 = question(3L, "Q3", "web");
    private long nextId = 1;

    private static Question question(Long id, String externalId, String category) {
        Question q = new Question(externalId, category, QuestionType.SHORT_ANSWER, "prompt " + externalId, "x", null, null);
        setId(q, id);
        return q;
    }

    private static void setId(Object entity, Long id) {
        try {
            Field f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private ModelResponse answer(String model, Question q, Verdict verdict, double score, long latency) {
        ModelResponse r = new ModelResponse(run, q, model, "a", latency, null,
            new ScoreResult(score, score, score, "a", null, false), verdict);
        setId(r, nextId++);
        return r;
    }

    @Test
    void countsWinsTiesAndCategories() {
        HeadToHead duel = HeadToHead.of("mock", "ollama:x", List.of(
            answer("mock", q1, Verdict.PASS, 1.0, 10), answer("ollama:x", q1, Verdict.FAIL, 0.0, 100),
            answer("mock", q2, Verdict.PASS, 1.0, 10), answer("ollama:x", q2, Verdict.PASS, 1.0, 100),
            answer("mock", q3, Verdict.NEEDS_REVIEW, 0.5, 40), answer("ollama:x", q3, Verdict.PASS, 0.9, 300)));

        assertEquals(3, duel.total());
        assertEquals(1, duel.a().wins());
        assertEquals(1, duel.b().wins());
        assertEquals(1, duel.bothPass());
        assertEquals(1, duel.ties());
        assertNull(duel.leader(), "one win each is a draw");
        assertEquals(2, duel.decisive().size());
        assertEquals(20.0, duel.a().averageLatencyMs(), 0.001);
        assertEquals(66.67, duel.b().passRate(), 0.01);

        assertEquals(List.of("algorithms", "web"), duel.categories().stream().map(HeadToHead.CategoryTally::category).toList());
        HeadToHead.CategoryTally algorithms = duel.categories().getFirst();
        assertEquals(1, algorithms.aWins());
        assertEquals(0, algorithms.bWins());
        assertEquals(1, algorithms.ties());
        assertEquals(1, duel.categories().get(1).bWins());
    }

    @Test
    void onlySharedQuestionsCountAndTheLatestAnswerIsUsed() {
        HeadToHead duel = HeadToHead.of("mock", "ollama:x", List.of(
            answer("mock", q1, Verdict.FAIL, 0.0, 10),          // older answer, replaced below
            answer("ollama:x", q1, Verdict.FAIL, 0.0, 100),
            answer("mock", q1, Verdict.PASS, 1.0, 10),          // latest answer from mock
            answer("mock", q3, Verdict.PASS, 1.0, 10)));        // ollama:x never answered Q3

        assertEquals(1, duel.total());
        assertEquals(1, duel.a().wins());
        assertEquals("mock", duel.leader());
        assertEquals(HeadToHead.Outcome.A_WINS, duel.matches().getFirst().outcome());
    }

    @Test
    void noSharedQuestionsIsEmpty() {
        HeadToHead duel = HeadToHead.of("mock", "ollama:x", List.of(answer("mock", q1, Verdict.PASS, 1.0, 10)));
        assertTrue(duel.isEmpty());
        assertNull(duel.leader());
        assertEquals(0.0, duel.a().passRate());
    }
}
