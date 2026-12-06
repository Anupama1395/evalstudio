package com.example.demo;

import com.example.demo.evaluation.scoring.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MetricsTest {

    @Test
    void exactMatchCorrectAnswer() {
        assertEquals(1.0,
            new ExactMatch().score("Stack", "stack"));
    }

    @Test
    void exactMatchIncorrectAnswer() {
        assertEquals(0.0,
            new ExactMatch().score("Stack", "Queue"));
    }

    @Test
    void tokenSimilarityPartialMatch() {
        assertEquals(1.0 / 3,
            new TokenSimilarity().score(
                "hello world", "hello java"), 0.0001);
    }

    @Test
    void compositeScoreCorrectAnswer() {
        CompositeScore metric = new CompositeScore(
            List.of(new ExactMatch(), new TokenSimilarity()));

        assertEquals(1.0, metric.score("Stack", "Stack"));
    }

    @Test
    void compositeRejectsEmptyMetrics() {
        assertThrows(IllegalArgumentException.class,
            () -> new CompositeScore(List.of()));
    }
}
