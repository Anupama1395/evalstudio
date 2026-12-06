package com.example.demo.evaluation;

import com.example.demo.dataset.EvaluationCase;
import com.example.demo.evaluation.scoring.*;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.ProviderRegistry;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EvaluationService extends EvaluationPipeline {

    private final ProviderRegistry providers;
    private final VerdictPolicy verdictPolicy;

    private final ScoringStrategy exact = new ExactMatch();
    private final ScoringStrategy similarity = new TokenSimilarity();
    private final ScoringStrategy combined = new CompositeScore(List.of(exact, similarity));

    public EvaluationService(ProviderRegistry providers, VerdictPolicy verdictPolicy) {
        this.providers = providers;
        this.verdictPolicy = verdictPolicy;
    }

    @Override
    protected LLMProvider createProvider(String name) {
        return providers.create(name);
    }

    @Override
    protected EvaluationResult evaluate(EvaluationCase item, String answer, long latency) {
        double overall = combined.score(item.expectedAnswer(), answer);
        return new EvaluationResult(
            item.id(),
            item.prompt(),
            item.expectedAnswer(),
            answer,
            exact.score(item.expectedAnswer(), answer),
            similarity.score(item.expectedAnswer(), answer),
            overall,
            latency,
            verdictPolicy.decide(overall)
        );
    }
}
