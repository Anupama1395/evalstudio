package com.example.demo.evaluation.event;

import com.example.demo.evaluation.Verdict;

/** Published after each model answer is scored and saved (Observer pattern). */
public record ResponseEvaluatedEvent(Long runId, Long responseId, String model, Verdict verdict) {}
