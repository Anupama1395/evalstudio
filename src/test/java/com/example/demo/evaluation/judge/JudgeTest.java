package com.example.demo.evaluation.judge;

import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.scoring.JudgeScorer;
import com.example.demo.evaluation.scoring.ScoringContext;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.MockProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** LLM-as-judge: Prototype rubrics, the Proxy, the Null Object and reading the judge's reply. */
class JudgeTest {

    private final Question question = new Question("OE01", "design-patterns", QuestionType.OPEN_ENDED,
        "Explain what the Observer design pattern is.", "Observer notifies all registered observers automatically "
        + "when the subject changes state, without tight coupling.", null, null);

    private static LLMProvider fixedReply(String reply, List<String> prompts) {
        return new LLMProvider() {
            public String name() { return "fake-judge"; }
            public String generate(String prompt) {
                prompts.add(prompt);
                return reply;
            }
        };
    }

    // ---------- Prototype

    @Test
    void catalogHandsOutCopiesSoPresetsNeverChange() {
        RubricCatalog catalog = new RubricCatalog();
        JudgeRubric custom = catalog.get("correctness").withInstruction("Be strict about terminology");

        assertEquals(List.of("Be strict about terminology"), custom.extraInstructions());
        assertTrue(catalog.get("correctness").extraInstructions().isEmpty(), "the prototype is unchanged");
        assertNotSame(catalog.get("clarity"), catalog.get("clarity"));
        assertTrue(custom.toPromptText().contains("Additional instruction: Be strict about terminology"));
        assertEquals("correctness", catalog.get(null).key(), "blank means the default rubric");
        assertThrows(RuntimeException.class, () -> catalog.get("no-such-rubric"));
    }

    // ---------- Reading the reply

    @Test
    void readsScoreAndReasonFromTheJudgesReply() {
        JudgeVerdict v = LlmJudge.parse("Sure!\n**SCORE: 4**\nREASON: Mostly right, misses coupling.");
        assertEquals(4, v.score());
        assertEquals("Mostly right, misses coupling.", v.reasoning());
        assertTrue(v.reliable());
        assertEquals(0.75, v.normalized());

        JudgeVerdict unreadable = LlmJudge.parse("I think it's pretty good.");
        assertFalse(unreadable.reliable());
        assertTrue(unreadable.reasoning().startsWith("Could not read a score"));
    }

    @Test
    void thePromptContainsRubricQuestionReferenceAndAnswer() {
        List<String> prompts = new ArrayList<>();
        new LlmJudge(fixedReply("SCORE: 5\nREASON: ok", prompts), new RubricCatalog().get("completeness"))
            .evaluate(question, "Observers get notified.");

        String prompt = prompts.getFirst();
        assertTrue(prompt.startsWith(LlmJudge.PROMPT_MARKER));
        assertTrue(prompt.contains("Rubric: Completeness"));
        assertTrue(prompt.contains("Reference answer: Observer notifies"));
        assertTrue(prompt.contains("Answer to grade: Observers get notified."));
    }

    // ---------- Proxy

    @Test
    void proxyCreatesTheRealJudgeOnlyWhenFirstNeeded() {
        AtomicInteger created = new AtomicInteger();
        JudgeProxy proxy = new JudgeProxy(() -> {
            created.incrementAndGet();
            return new LlmJudge(fixedReply("SCORE: 5\nREASON: ok", new ArrayList<>()), new RubricCatalog().get(null));
        }, "fake", 10);

        assertFalse(proxy.isInitialized());
        assertEquals(0, created.get(), "nothing is created for runs without open-ended questions");
        proxy.evaluate(question, "a");
        proxy.evaluate(question, "b");
        assertEquals(1, created.get(), "created once, then reused");
    }

    @Test
    void proxyEnforcesTheCallBudget() {
        List<String> prompts = new ArrayList<>();
        JudgeProxy proxy = new JudgeProxy(() -> new LlmJudge(fixedReply("SCORE: 5\nREASON: ok", prompts),
            new RubricCatalog().get(null)), "fake", 2);

        assertTrue(proxy.evaluate(question, "a").reliable());
        assertTrue(proxy.evaluate(question, "b").reliable());
        JudgeVerdict third = proxy.evaluate(question, "c");
        assertFalse(third.reliable());
        assertTrue(third.reasoning().contains("budget of 2 calls"));
        assertEquals(2, prompts.size(), "the real judge was not called a third time");
    }

    @Test
    void proxyTurnsAJudgeFailureIntoAReview() {
        JudgeProxy proxy = new JudgeProxy(() -> { throw new IllegalStateException("Ollama is down"); }, "fake", 5);

        JudgeVerdict verdict = proxy.evaluate(question, "a");
        assertFalse(verdict.reliable());
        assertTrue(verdict.reasoning().contains("Ollama is down"));
    }

    // ---------- Null Object and the scorer

    @Test
    void withoutAJudgeOpenEndedAnswersNeedReview() {
        ScoreResult result = new JudgeScorer().score(question, "Observers are notified.", ScoringContext.NONE);

        assertTrue(result.needsReview());
        assertTrue(result.executionOutput().contains("No judge model was chosen"));
        assertSame(NoJudge.INSTANCE, ScoringContext.NONE.judge());
    }

    @Test
    void theJudgesScoreBecomesTheOverallScore() {
        Judge four = new Judge() {
            public JudgeVerdict evaluate(Question q, String a) { return new JudgeVerdict(4, "minor gaps", true); }
            public String describe() { return "fake (Correctness)"; }
        };

        ScoreResult result = new JudgeScorer().score(question, "Observers are notified.", new ScoringContext(four));

        assertEquals(0.75, result.overallScore());
        assertFalse(result.needsReview());
        assertTrue(result.executionOutput().contains("Score: 4/5"));
        assertTrue(result.executionOutput().contains("fake (Correctness)"));
    }

    @Test
    void anEmptyAnswerScoresOneWithoutCallingTheJudge() {
        Judge mustNotBeCalled = new Judge() {
            public JudgeVerdict evaluate(Question q, String a) { throw new AssertionError("judge called"); }
            public String describe() { return "x"; }
        };
        ScoreResult result = new JudgeScorer().score(question, "  ", new ScoringContext(mustNotBeCalled));
        assertEquals(0.0, result.overallScore());
    }

    @Test
    void mockJudgeRewardsAnswersThatCoverTheReference() {
        RubricCatalog catalog = new RubricCatalog();
        LlmJudge judge = new LlmJudge(new MockProvider(), catalog.get(null));

        JudgeVerdict good = judge.evaluate(question, "Observer: when the subject changes state, all registered "
            + "observers are notified automatically, which avoids tight coupling.");
        JudgeVerdict bad = judge.evaluate(question, "It is a way to store data in tables.");

        assertTrue(good.score() >= 4, "good answer scored " + good.score());
        assertTrue(bad.score() <= 2, "bad answer scored " + bad.score());
    }
}
