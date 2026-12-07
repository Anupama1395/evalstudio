package com.example.demo.evaluation.playground;

import com.example.demo.evaluation.ModelRunner;
import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.Verdict;
import com.example.demo.evaluation.VerdictPolicy;
import com.example.demo.evaluation.scoring.ShortAnswerScorer;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.OllamaAdapter;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.shared.EvalStudioException;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The Playground: one prompt, several models, answers side by side. Nothing is saved.
 * Models are created by the same registry as real runs (Factory Method + decorators), and an
 * optional expected answer is scored with the same short-answer scorer and verdict thresholds.
 */
@Service
public class PlaygroundService {

    public static final int MAX_PROMPT = 4000;
    public static final int MAX_MODELS = 6;

    public record Answer(String model, String label, String text, long latencyMs, Double score, Verdict verdict,
                         String error) {
        public boolean failed() { return error != null; }
        public Integer scorePercent() { return score == null ? null : (int) Math.round(score * 100); }
    }

    /**
     * @param totalMs  how long the user waited for all the answers
     * @param parallel whether the models were asked at the same time
     */
    public record Result(String prompt, String expected, List<Answer> answers, long totalMs, boolean parallel) {
        public boolean scored() { return expected != null; }

        /** Time the same answers would have taken one after another (the sum of the latencies). */
        public long sequentialMs() {
            return answers.stream().mapToLong(Answer::latencyMs).sum();
        }

        /** The quickest model that answered without an error. */
        public String fastest() {
            List<Answer> ok = answers.stream().filter(a -> !a.failed()).toList();
            return ok.size() < 2 ? null
                : ok.stream().min(Comparator.comparingLong(Answer::latencyMs)).map(Answer::model).orElse(null);
        }

        /** The highest-scoring model when an expected answer was given and the top score is unique. */
        public String best() {
            if (!scored()) return null;
            List<Answer> ok = answers.stream().filter(a -> a.score() != null).sorted(
                Comparator.comparingDouble(Answer::score).reversed()).toList();
            if (ok.size() < 2 || ok.get(0).score().equals(ok.get(1).score())) return null;
            return ok.get(0).model();
        }
    }

    private final ProviderRegistry providers;
    private final ShortAnswerScorer scorer;
    private final VerdictPolicy verdicts;
    private final ModelRunner runner;

    public PlaygroundService(ProviderRegistry providers, ShortAnswerScorer scorer, VerdictPolicy verdicts,
                             ModelRunner runner) {
        this.providers = providers;
        this.scorer = scorer;
        this.verdicts = verdicts;
        this.runner = runner;
    }

    public int maxParallel() {
        return runner.maxParallel();
    }

    public Result ask(String prompt, String expected, List<String> models) {
        return ask(prompt, expected, models, false);
    }

    /** @param parallel ask the models at the same time (bounded by the shared ModelRunner pool) */
    public Result ask(String prompt, String expected, List<String> models, boolean parallel) {
        String cleanPrompt = prompt == null ? "" : prompt.strip();
        if (cleanPrompt.isEmpty()) throw new EvalStudioException("Type a prompt to send to the models");
        if (cleanPrompt.length() > MAX_PROMPT) {
            throw new EvalStudioException("The prompt is too long (at most " + MAX_PROMPT + " characters)");
        }
        List<String> chosen = models == null ? List.of() : models.stream().distinct().toList();
        if (chosen.isEmpty()) throw new EvalStudioException("Choose at least one model");
        if (chosen.size() > MAX_MODELS) throw new EvalStudioException("Choose at most " + MAX_MODELS + " models");
        String cleanExpected = expected == null || expected.isBlank() ? null : expected.strip();

        long start = System.nanoTime();
        List<Answer> answers = runner.map(chosen, parallel, model -> askOne(model, cleanPrompt, cleanExpected));
        long totalMs = (System.nanoTime() - start) / 1_000_000;
        return new Result(cleanPrompt, cleanExpected, answers, totalMs, parallel && chosen.size() > 1);
    }

    private Answer askOne(String model, String prompt, String expected) {
        String label = model.startsWith(OllamaAdapter.PREFIX) ? model.substring(OllamaAdapter.PREFIX.length()) : model;
        try {
            if (!providers.isAvailable(model)) {
                return new Answer(model, label, null, 0, null, null, "This model is not available right now");
            }
            LLMProvider provider = providers.create(model, false);
            long start = System.nanoTime();
            String text = provider.generate(prompt);
            long latency = (System.nanoTime() - start) / 1_000_000;
            if (expected == null) return new Answer(model, label, text, latency, null, null, null);
            ScoreResult score = scorer.score(expected, text);
            return new Answer(model, label, text, latency, score.overallScore(), verdicts.decide(score), null);
        } catch (RuntimeException e) {
            return new Answer(model, label, null, 0, null, null, e.getMessage() == null ? "The model call failed" : e.getMessage());
        }
    }
}
