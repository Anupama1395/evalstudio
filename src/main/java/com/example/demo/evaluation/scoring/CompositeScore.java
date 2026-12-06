package com.example.demo.evaluation.scoring;

import java.util.List;

public class CompositeScore implements ScoringStrategy {

    private final List<ScoringStrategy> metrics;

    public CompositeScore(List<ScoringStrategy> metrics) {
        if (metrics.isEmpty()) {
            throw new IllegalArgumentException(
                "At least one metric is required");
        }
        this.metrics = List.copyOf(metrics);
    }

    @Override
    public double score(String expected, String actual) {
        return metrics.stream()
            .mapToDouble(m -> m.score(expected, actual))
            .average()
            .orElseThrow();
    }
}
