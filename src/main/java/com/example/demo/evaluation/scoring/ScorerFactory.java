package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.QuestionType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Picks the QuestionScorer strategy for a question type. New scorers register themselves. */
@Component
public class ScorerFactory {

    private final Map<QuestionType, QuestionScorer> scorers = new EnumMap<>(QuestionType.class);

    public ScorerFactory(List<QuestionScorer> available) {
        for (QuestionScorer scorer : available) {
            scorers.put(scorer.supports(), scorer);
        }
    }

    public QuestionScorer forType(QuestionType type) {
        QuestionScorer scorer = scorers.get(type);
        if (scorer == null) throw new IllegalStateException("No scorer for " + type);
        return scorer;
    }
}
