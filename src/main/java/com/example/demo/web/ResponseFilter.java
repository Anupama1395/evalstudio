package com.example.demo.web;

import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.Verdict;
import java.util.List;

/** The run page's filter form as one object; extracted from RunController (refactoring pass 2). */
public record ResponseFilter(String model, Verdict verdict, String category) {

    public List<ModelResponse> apply(List<ModelResponse> responses) {
        return responses.stream()
            .filter(r -> isBlank(model) || r.getModelName().equals(model))
            .filter(r -> verdict == null || r.getFinalVerdict() == verdict)
            .filter(r -> isBlank(category) || r.getQuestion().getCategory().equals(category))
            .toList();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
