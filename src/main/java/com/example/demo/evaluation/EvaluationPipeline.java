package com.example.demo.evaluation;

import com.example.demo.dataset.EvaluationCase;
import com.example.demo.inference.LLMProvider;
import java.util.ArrayList;
import java.util.List;

/**
 * Design pattern: Template Method.
 * execute() fixes the order of steps; subclasses supply the provider and the scoring.
 */
public abstract class EvaluationPipeline {

    public final List<EvaluationResult> execute(EvaluationRequest request) {
        LLMProvider provider = createProvider(request.getProvider());
        List<EvaluationResult> results = new ArrayList<>();

        for (EvaluationCase item : request.getCases()) {
            long start = System.nanoTime();
            String answer = provider.generate(item.prompt());
            long latency = (System.nanoTime() - start) / 1_000_000;
            results.add(evaluate(item, answer, latency));
        }
        return List.copyOf(results);
    }

    protected abstract LLMProvider createProvider(String name);

    protected abstract EvaluationResult evaluate(EvaluationCase item, String answer, long latency);
}
