package com.example.demo.evaluation;

/**
 * Output of a scorer. Scores are 0..1. "needsReview" forces a human look regardless of the
 * score (for example a timeout, or no option letter found in a multiple-choice answer).
 */
public record ScoreResult(
    double exactMatch,
    double similarity,
    double overallScore,
    String extractedAnswer,
    String executionOutput,
    boolean needsReview
) {
    public static ScoreResult providerError(String message) {
        return new ScoreResult(0, 0, 0, null, "Model call failed: " + message, true);
    }
}
