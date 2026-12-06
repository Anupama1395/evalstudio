package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.llm.*;
import com.example.demo.metrics.*;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EvaluationService extends EvaluationPipeline {

    private final ScoringStrategy exact = new ExactMatch();
    private final ScoringStrategy similarity = new TokenSimilarity();

    private final ScoringStrategy combined =
        new CompositeScore(List.of(exact, similarity));

    @Override
    protected LLMProvider createProvider(String name) {

        ProviderFactory factory = switch (name) {
            case "mock" -> new ProviderFactory.MockFactory();
            case "ollama" -> new ProviderFactory.OllamaFactory();
            default -> throw new IllegalArgumentException(
                "Unsupported model provider");
        };

        return factory.createProvider();
    }

    @Override
    protected EvaluationResult evaluate(
            EvaluationCase item, String answer, long latency) {

        return new EvaluationResult(
            item.id(),
            item.prompt(),
            item.expectedAnswer(),
            answer,
            exact.score(item.expectedAnswer(), answer),
            similarity.score(item.expectedAnswer(), answer),
            combined.score(item.expectedAnswer(), answer),
            latency
        );
    }
}
