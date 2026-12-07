package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Exact match 40% + contains-expected 40% + token similarity 20%. */
@Component
public class ShortAnswerScorer implements QuestionScorer {

    private final ScoringStrategy exact = new ExactMatch();
    private final ScoringStrategy contains = new ContainsMatch();
    private final ScoringStrategy similarity = new TokenSimilarity();
    private final ScoringStrategy overall;

    public ShortAnswerScorer() {
        Map<ScoringStrategy, Double> weights = new LinkedHashMap<>();
        weights.put(exact, 0.4);
        weights.put(contains, 0.4);
        weights.put(similarity, 0.2);
        this.overall = CompositeScore.weighted(weights);
    }

    @Override
    public QuestionType supports() {
        return QuestionType.SHORT_ANSWER;
    }

    @Override
    public ScoreResult score(Question question, String answer) {
        return score(question.getExpectedAnswer(), answer);
    }

    /** Scores free text against an expected answer; also used by the Playground. */
    public ScoreResult score(String expected, String answer) {
        return new ScoreResult(
            exact.score(expected, answer),
            similarity.score(expected, answer),
            overall.score(expected, answer),
            answer == null ? null : answer.strip(),
            null,
            answer == null || answer.isBlank());
    }
}
