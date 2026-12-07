package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.judge.Judge;
import com.example.demo.evaluation.judge.JudgeVerdict;
import org.springframework.stereotype.Component;

/**
 * Scores OPEN_ENDED questions with the run's LLM judge (Strategy: one more QuestionScorer, the
 * other scorers did not change). Exact match and token similarity against the reference are
 * kept as cheap second opinions; the judge's 1–5 score decides the overall score.
 */
@Component
public class JudgeScorer implements QuestionScorer {

    private final ScoringStrategy exact = new ExactMatch();
    private final ScoringStrategy similarity = new TokenSimilarity();

    @Override
    public QuestionType supports() {
        return QuestionType.OPEN_ENDED;
    }

    @Override
    public ScoreResult score(Question question, String answer) {
        return score(question, answer, ScoringContext.NONE);
    }

    @Override
    public ScoreResult score(Question question, String answer, ScoringContext context) {
        Judge judge = context.judge();
        JudgeVerdict verdict = answer == null || answer.isBlank()
            ? new JudgeVerdict(1, "The model gave no answer.", true)
            : judge.evaluate(question, answer);
        String expected = question.getExpectedAnswer();
        return new ScoreResult(
            exact.score(expected, answer),
            similarity.score(expected, answer),
            verdict.normalized(),
            answer == null ? null : answer.strip(),
            "Judge: " + judge.describe() + "\nScore: " + verdict.score() + "/5"
                + (verdict.reliable() ? "" : " (not reliable, needs review)") + "\nReason: " + verdict.reasoning(),
            !verdict.reliable());
    }
}
