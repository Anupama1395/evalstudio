package com.example.demo;

import com.example.demo.evaluation.scoring.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MetricsTest {

    @Test
    void exactMatchCorrectAnswer() {
        assertEquals(1.0, new ExactMatch().score("Stack", "stack"));
    }

    @Test
    void exactMatchIncorrectAnswer() {
        assertEquals(0.0, new ExactMatch().score("Stack", "Queue"));
    }

    @Test
    void exactMatchIgnoresTrailingPunctuationAndMarkdown() {
        assertEquals(1.0, new ExactMatch().score("Decorator", "**Decorator.**"));
    }

    @Test
    void tokenSimilarityPartialMatch() {
        assertEquals(1.0 / 3, new TokenSimilarity().score("hello world", "hello java"), 0.0001);
    }

    @Test
    void containsMatchFindsWholePhrase() {
        assertEquals(1.0, new ContainsMatch().score("TCP", "The answer is TCP"));
        assertEquals(1.0, new ContainsMatch().score("3NF", "Third normal form (3NF)"));
    }

    @Test
    void containsMatchRejectsPartOfAWord() {
        assertEquals(0.0, new ContainsMatch().score("stack", "stacks of plates"));
    }

    @Test
    void compositeScoreCorrectAnswer() {
        CompositeScore metric = new CompositeScore(List.of(new ExactMatch(), new TokenSimilarity()));
        assertEquals(1.0, metric.score("Stack", "Stack"));
    }

    @Test
    void weightedCompositeUsesNormalizedWeights() {
        Map<ScoringStrategy, Double> weights = new LinkedHashMap<>();
        weights.put((e, a) -> 1.0, 3.0);
        weights.put((e, a) -> 0.0, 1.0);
        assertEquals(0.75, CompositeScore.weighted(weights).score("x", "y"), 0.0001);
    }

    @Test
    void compositeRejectsEmptyMetrics() {
        assertThrows(IllegalArgumentException.class, () -> new CompositeScore(List.of()));
    }
}
