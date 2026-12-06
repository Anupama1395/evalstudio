package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.Verdict;
import com.example.demo.evaluation.VerdictPolicy;
import com.example.demo.evaluation.code.PythonRunner;
import com.example.demo.shared.EvalStudioProperties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ScorersTest {

    private final VerdictPolicy policy = new VerdictPolicy(EvalStudioProperties.defaults());
    private final Question tcp = new Question("CS04", "networking", QuestionType.SHORT_ANSWER,
        "Which protocol is reliable?", "TCP", null, null);
    private final Question mcq = new Question("MC01", "algorithms", QuestionType.MULTIPLE_CHOICE,
        "Which sort is stable?", "C", "Quicksort|Heapsort|Merge sort", null);

    @Test
    void shortAnswerExactIsPass() {
        assertEquals(Verdict.PASS, policy.decide(new ShortAnswerScorer().score(tcp, "TCP")));
    }

    @Test
    void shortAnswerInsideSentenceNeedsReview() {
        ScoreResult r = new ShortAnswerScorer().score(tcp, "The answer is TCP");
        assertEquals(0.45, r.overallScore(), 0.0001);
        assertEquals(Verdict.NEEDS_REVIEW, policy.decide(r));
    }

    @Test
    void shortAnswerWrongIsFail() {
        assertEquals(Verdict.FAIL, policy.decide(new ShortAnswerScorer().score(tcp, "UDP")));
    }

    @Test
    void multipleChoiceCorrectAndWrong() {
        MultipleChoiceScorer scorer = new MultipleChoiceScorer();
        assertEquals(Verdict.PASS, policy.decide(scorer.score(mcq, "C")));
        assertEquals(Verdict.FAIL, policy.decide(scorer.score(mcq, "B")));
    }

    @Test
    void multipleChoiceWithoutLetterNeedsReview() {
        assertEquals(Verdict.NEEDS_REVIEW, policy.decide(new MultipleChoiceScorer().score(mcq, "not sure")));
    }

    @Test
    void codeScorerRunsTheTests() {
        Question q = new Question("PY01", "basics", QuestionType.CODE_PYTHON, "add", null, null,
            "assert add(2, 3) == 5");
        CodeExecutionScorer scorer = new CodeExecutionScorer(new PythonRunner(EvalStudioProperties.defaults()));
        assertEquals(Verdict.PASS, policy.decide(scorer.score(q, "```python\ndef add(a, b):\n    return a + b\n```")));
        assertEquals(Verdict.FAIL, policy.decide(scorer.score(q, "```python\ndef add(a, b):\n    return a - b\n```")));
        assertEquals(Verdict.FAIL, policy.decide(scorer.score(q, "Just add the numbers.")));
    }

    @Test
    void verdictThresholds() {
        assertEquals(Verdict.PASS, policy.decide(0.8));
        assertEquals(Verdict.NEEDS_REVIEW, policy.decide(0.79));
        assertEquals(Verdict.NEEDS_REVIEW, policy.decide(0.4));
        assertEquals(Verdict.FAIL, policy.decide(0.39));
    }
}
