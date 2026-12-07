package com.example.demo.evaluation;

import com.example.demo.dataset.Question;
import com.example.demo.evaluation.event.ResponseEvaluatedEvent;
import com.example.demo.evaluation.judge.JudgeFactory;
import com.example.demo.evaluation.scoring.ScoringContext;
import com.example.demo.evaluation.scoring.ScorerFactory;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.PromptBuilder;
import com.example.demo.inference.ProviderRegistry;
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

    public LlmEvaluationPipeline(ProviderRegistry providers, PromptBuilder prompts, ScorerFactory scorers,
                                 VerdictPolicy verdicts, ModelResponseRepository responses,
                                 CancellationRegistry cancellations, ApplicationEventPublisher events,
                                 JudgeFactory judges) {
        this.providers = providers;
        this.prompts = prompts;
        this.scorers = scorers;
        this.verdicts = verdicts;
        this.responses = responses;
        this.cancellations = cancellations;
        this.events = events;
        this.judges = judges;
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
