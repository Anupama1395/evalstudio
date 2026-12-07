package com.example.demo.evaluation.scoring;

import com.example.demo.evaluation.judge.Judge;
import com.example.demo.evaluation.judge.NoJudge;

/** Per-run things a scorer may need. Today: the run's judge for open-ended questions. */
public record ScoringContext(Judge judge) {

    public static final ScoringContext NONE = new ScoringContext(NoJudge.INSTANCE);
}
