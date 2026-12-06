package com.example.demo.evaluation.scoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Design pattern: Composite.
 *
 * A CompositeScore is a ScoringStrategy made of other ScoringStrategies. Callers treat
 * one metric and a weighted combination of metrics the same way.
 */
public class CompositeScore implements ScoringStrategy {

    private final List<ScoringStrategy> metrics;
    private final List<Double> weights;

    /** Equal weights. */
    public CompositeScore(List<ScoringStrategy> metrics) {
        this(metrics, metrics.stream().map(m -> 1.0).toList());
    }

    private CompositeScore(List<ScoringStrategy> metrics, List<Double> weights) {
        if (metrics.isEmpty()) {
            throw new IllegalArgumentException("At least one metric is required");
        }
        double total = weights.stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0) {
            throw new IllegalArgumentException("Weights must add up to more than zero");
        }
        this.metrics = List.copyOf(metrics);
        this.weights = weights.stream().map(w -> w / total).toList();
    }

    /** Weighted combination; weights are normalized to sum to 1. Use a LinkedHashMap for order. */
    public static CompositeScore weighted(Map<ScoringStrategy, Double> weightedMetrics) {
        return new CompositeScore(new ArrayList<>(weightedMetrics.keySet()),
            new ArrayList<>(weightedMetrics.values()));
    }

    @Override
    public double score(String expected, String actual) {
        double sum = 0;
        for (int i = 0; i < metrics.size(); i++) {
            sum += weights.get(i) * metrics.get(i).score(expected, actual);
        }
        return sum;
    }
}
