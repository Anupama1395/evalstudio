package com.example.demo.analytics;

/** Metrics for one model in one run. Rates are percentages (0..100). */
public record ModelSummary(
    String model,
    int total,
    int passed,
    int failed,
    int needsReview,
    int errors,
    double passRate,
    double averageScore,
    double averageLatencyMs
) {}
