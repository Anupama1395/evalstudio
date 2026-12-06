package com.example.demo.evaluation;

public record EvaluationResult(
    String caseId,
    String prompt,
    String expectedAnswer,
    String actualAnswer,
    double exactMatch,
    double similarity,
    double overallScore,
    long latencyMs,
    Verdict verdict
) {}
