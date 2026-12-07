package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;

/**
 * Design pattern: Strategy (question level).
 * One scorer per question type; ScorerFactory picks the right one at runtime.
 */
public interface QuestionScorer {

    QuestionType supports();

    ScoreResult score(Question question, String answer);

    /**
     * Scores with per-run context (such as the run's LLM judge). Scorers that need no context
     * keep the default, so adding the judge did not change any existing scorer.
     */
    default ScoreResult score(Question question, String answer, ScoringContext context) {
        return score(question, answer);
    }
}
