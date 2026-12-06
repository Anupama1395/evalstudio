package com.example.demo.analytics;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Everything the run page and its charts need. */
public record RunSummary(
    List<ModelSummary> models,
    List<String> categories,
    Map<String, Map<String, Double>> categoryPassRate,
    int totalResponses,
    int needsReview
) {
    public ModelSummary best() {
        return models.stream().max(Comparator.comparingDouble(ModelSummary::passRate)).orElse(null);
    }
}
