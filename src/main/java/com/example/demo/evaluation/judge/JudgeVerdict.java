package com.example.demo.evaluation.judge;

/**
 * What the judge decided: a score from 1 (wrong) to 5 (excellent) and its reasoning.
 * {@code reliable} is false when no real judgement was made (no judge, judge failed, budget used
 * up, unreadable reply); such answers always go to a human reviewer.
 */
public record JudgeVerdict(int score, String reasoning, boolean reliable) {

    public JudgeVerdict {
        score = Math.max(1, Math.min(5, score));
    }

    public static JudgeVerdict unreliable(String reason) {
        return new JudgeVerdict(1, reason, false);
    }

    /** 1..5 mapped onto EvalStudio's 0..1 score: 1 → 0.0, 3 → 0.5, 5 → 1.0. */
    public double normalized() {
        return (score - 1) / 4.0;
    }
}
