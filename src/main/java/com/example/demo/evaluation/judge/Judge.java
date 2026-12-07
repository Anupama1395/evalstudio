package com.example.demo.evaluation.judge;

import com.example.demo.dataset.Question;

/** Grades a free-text answer against the question's reference answer. */
public interface Judge {

    JudgeVerdict evaluate(Question question, String answer);

    /** Name shown with the verdict, e.g. "llama3.2:3b (Correctness)". */
    String describe();
}
