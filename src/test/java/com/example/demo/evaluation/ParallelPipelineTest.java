package com.example.demo.evaluation;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.scoring.ScoringContext;
import com.example.demo.inference.LLMProvider;
import com.example.demo.shared.EvalStudioProperties;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The Template Method's forEachModel hook: same steps per model, scheduled sequentially or in parallel. */
class ParallelPipelineTest {

    private final ModelRunner runner = new ModelRunner(EvalStudioProperties.defaults());
    private final List<Question> questions = List.of(
        new Question("Q1", "c", QuestionType.SHORT_ANSWER, "p1", "x", null, null),
        new Question("Q2", "c", QuestionType.SHORT_ANSWER, "p2", "x", null, null),
        new Question("Q3", "c", QuestionType.SHORT_ANSWER, "p3", "x", null, null));

    @AfterEach
    void stop() {
        runner.shutdown();
    }

    /** A pipeline whose "models" record which thread answered; both models must be mid-run at once. */
    private class RecordingPipeline extends EvaluationPipeline {
        final List<String> recorded = new CopyOnWriteArrayList<>();
        final Set<String> threads = ConcurrentHashMap.newKeySet();
        final CountDownLatch bothStarted = new CountDownLatch(2);
        volatile boolean overlapped;

        @Override
        protected LLMProvider createProvider(String model, boolean useCache) {
            bothStarted.countDown();
            return new LLMProvider() {
                @Override public String name() { return model; }
                @Override public String generate(String prompt) {
                    try {
                        overlapped |= bothStarted.await(50, TimeUnit.MILLISECONDS);
                    } catch (InterruptedException e) {
                        throw new IllegalStateException(e);
                    }
                    return model + ":" + prompt;
                }
            };
        }
        @Override protected String buildPrompt(Question q) { return q.getPrompt(); }
        @Override protected ScoreResult score(Question q, String a, ScoringContext c) { return new ScoreResult(1, 1, 1, a, null, false); }
        @Override protected void record(EvaluationRun run, Question q, String model, String answer, long ms, String error, ScoreResult s) {
            recorded.add(answer);
            threads.add(Thread.currentThread().getName());
        }
        @Override protected void forEachModel(EvaluationRun run, Consumer<String> evaluateModel) {
            runner.map(run.getModelNames(), run.isParallelModels(), m -> { evaluateModel.accept(m); return m; });
        }
    }

    private EvaluationRun run(boolean parallel) {
        EvaluationRun run = new EvaluationRun(new Dataset("d", null, "d.csv"), "r", List.of("m1", "m2"), List.of(1L, 2L, 3L), false);
        run.runModelsInParallel(parallel);
        return run;
    }

    @Test
    void parallelRunAsksBothModelsAtTheSameTimeAndRecordsEveryAnswer() {
        RecordingPipeline pipeline = new RecordingPipeline();
        pipeline.execute(run(true), questions);

        assertEquals(6, pipeline.recorded.size(), "every model answers every question");
        assertTrue(pipeline.recorded.containsAll(List.of("m1:p1", "m1:p3", "m2:p1", "m2:p3")));
        assertTrue(pipeline.overlapped, "the two models' loops ran at the same time");
        assertEquals(2, pipeline.threads.size(), "one pool thread per model");
    }

    @Test
    void sequentialRunKeepsTheOriginalOrder() {
        RecordingPipeline pipeline = new RecordingPipeline();
        pipeline.execute(run(false), questions);

        assertEquals(List.of("m1:p1", "m1:p2", "m1:p3", "m2:p1", "m2:p2", "m2:p3"), pipeline.recorded);
        assertEquals(1, pipeline.threads.size());
    }
}
