package com.example.demo.evaluation;

import com.example.demo.dataset.Question;
import com.example.demo.inference.LLMProvider;
import java.util.List;

/**
 * Design pattern: Template Method.
 *
 * execute() is the template: it fixes the order of the steps for every run
 * (for each model, for each question: check cancel, build prompt, call model, time it,
 * score it, record it). Subclasses fill in the individual steps.
 * The method is final so no subclass can change the order.
 */
public abstract class EvaluationPipeline {

    public final void execute(EvaluationRun run, List<Question> questions) {
        for (String model : run.getModelNames()) {
            LLMProvider provider = createProvider(model, run.isUseCache());

            for (Question question : questions) {
                if (isCancelled(run.getId())) {
                    return;
                }
                String prompt = buildPrompt(question);

                long start = System.nanoTime();
                String answer;
                String error = null;
                try {
                    answer = provider.generate(prompt);
                } catch (RuntimeException e) {
                    answer = "";
                    error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                }
                long latencyMs = (System.nanoTime() - start) / 1_000_000;

                ScoreResult score = error == null ? score(question, answer) : ScoreResult.providerError(error);
                record(run, question, model, answer, latencyMs, error, score);
            }
        }
    }

    protected abstract LLMProvider createProvider(String model, boolean useCache);

    protected abstract String buildPrompt(Question question);

    protected abstract ScoreResult score(Question question, String answer);

    protected abstract void record(EvaluationRun run, Question question, String model, String answer,
                                   long latencyMs, String error, ScoreResult score);

    /** Hook with a default; subclasses may override. */
    protected boolean isCancelled(Long runId) {
        return false;
    }
}
