package com.example.demo.analytics;

import com.example.demo.dataset.Question;
import com.example.demo.evaluation.ModelResponse;
import java.util.Map;

/** A question where the models got different final verdicts. */
public record Disagreement(Question question, Map<String, ModelResponse> byModel) {}
