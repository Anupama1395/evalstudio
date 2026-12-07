package com.example.demo.evaluation;

import com.example.demo.dataset.Question;
import com.example.demo.evaluation.event.ResponseEvaluatedEvent;
import com.example.demo.evaluation.judge.JudgeFactory;
import com.example.demo.evaluation.scoring.ScoringContext;
import com.example.demo.evaluation.scoring.ScorerFactory;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.PromptBuilder;
import com.example.demo.inference.ProviderRegistry;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** The concrete pipeline: real providers, type-specific prompts and scorers, saved results. */
@Component
public class LlmEvaluationPipeline extends EvaluationPipeline {

    private final ProviderRegistry providers;
    private final PromptBuilder prompts;
    private final ScorerFactory scorers;
    private final VerdictPolicy verdicts;
    private final ModelResponseRepository responses;
    private final CancellationRegistry cancellations;
    private final ApplicationEventPublisher events;
    private final JudgeFactory judges;
    private final ModelRunner modelRunner;

    public LlmEvaluationPipeline(ProviderRegistry providers, PromptBuilder prompts, ScorerFactory scorers,
                                 VerdictPolicy verdicts, ModelResponseRepository responses,
                                 CancellationRegistry cancellations, ApplicationEventPublisher events,
                                 JudgeFactory judges, ModelRunner modelRunner) {
        this.providers = providers;
        this.prompts = prompts;
        this.scorers = scorers;
        this.verdicts = verdicts;
        this.responses = responses;
        this.cancellations = cancellations;
        this.events = events;
        this.judges = judges;
        this.modelRunner = modelRunner;
    }

    /**
     * With "run models in parallel", each model's loop runs on its own thread of the shared
     * ModelRunner pool. What the loops share is thread-safe: responses are saved in their own
     * transactions, the progress counter is one atomic UPDATE, the judge proxy is synchronized,
     * the response cache is a synchronized map, and each Python check gets its own temp folder.
     */
    @Override
    protected void forEachModel(EvaluationRun run, Consumer<String> evaluateModel) {
        modelRunner.map(run.getModelNames(), run.isParallelModels(), model -> {
            evaluateModel.accept(model);
            return model;
        });
    }

    @Override
    protected LLMProvider createProvider(String model, boolean useCache) {
        return providers.create(model, useCache);
    }

    @Override
    protected String buildPrompt(Question question) {
        return prompts.build(question);
    }

    @Override
    protected ScoringContext createScoringContext(EvaluationRun run) {
        return new ScoringContext(judges.forRun(run));
    }

    @Override
    protected ScoreResult score(Question question, String answer, ScoringContext context) {
        return scorers.forType(question.getType()).score(question, answer, context);
    }

    @Override
    protected void record(EvaluationRun run, Question question, String model, String answer,
                          long latencyMs, String error, ScoreResult score) {
        Verdict verdict = verdicts.decide(score);
        ModelResponse saved = responses.save(
            new ModelResponse(run, question, model, answer, latencyMs, error, score, verdict));
        events.publishEvent(new ResponseEvaluatedEvent(run.getId(), saved.getId(), model, verdict));
    }

    @Override
    protected boolean isCancelled(Long runId) {
        return cancellations.isRequested(runId);
    }
}
