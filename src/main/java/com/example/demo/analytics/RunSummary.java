package com.example.demo.analytics;

import com.example.demo.evaluation.EvaluationResult;
import com.example.demo.evaluation.Verdict;
import java.util.List;

/** Aggregate metrics for one evaluation; extracted from the controller. */
public record RunSummary(
    int total,
    double accuracy,
    double overall,
    double averageLatencyMs,
    long failures,
    long needsReview
) {
    public static RunSummary from(List<EvaluationResult> results) {
        return new RunSummary(
            results.size(),
            results.stream().mapToDouble(EvaluationResult::exactMatch).average().orElse(0) * 100,
            results.stream().mapToDouble(EvaluationResult::overallScore).average().orElse(0) * 100,
            results.stream().mapToLong(EvaluationResult::latencyMs).average().orElse(0),
            results.stream().filter(r -> r.verdict() == Verdict.FAIL).count(),
            results.stream().filter(r -> r.verdict() == Verdict.NEEDS_REVIEW).count()
        );
    }
}
