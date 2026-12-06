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
}
