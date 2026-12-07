package com.example.demo.evaluation.judge;

import com.example.demo.dataset.Question;

/**
 * Design pattern: Null Object.
 *
 * Used when a run has no judge model. It behaves like a judge (so callers never check for
 * null), and its verdict sends every open-ended answer to human review.
 */
public enum NoJudge implements Judge {
    INSTANCE;

    @Override
    public JudgeVerdict evaluate(Question question, String answer) {
        return JudgeVerdict.unreliable("No judge model was chosen for this run; please review this answer.");
    }

    @Override
    public String describe() {
        return "no judge";
    }
}
