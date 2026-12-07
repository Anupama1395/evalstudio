package com.example.demo.evaluation.playground;

import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.Verdict;
import com.example.demo.evaluation.VerdictPolicy;
import com.example.demo.evaluation.scoring.ShortAnswerScorer;
import com.example.demo.inference.LLMProvider;
import com.example.demo.inference.OllamaAdapter;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.shared.EvalStudioException;
import java.util.ArrayList;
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

    public record Result(String prompt, String expected, List<Answer> answers) {
        public boolean scored() { return expected != null; }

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

    public PlaygroundService(ProviderRegistry providers, ShortAnswerScorer scorer, VerdictPolicy verdicts) {
        this.providers = providers;
        this.scorer = scorer;
        this.verdicts = verdicts;
    }

    public Result ask(String prompt, String expected, List<String> models) {
        String cleanPrompt = prompt == null ? "" : prompt.strip();
        if (cleanPrompt.isEmpty()) throw new EvalStudioException("Type a prompt to send to the models");
        if (cleanPrompt.length() > MAX_PROMPT) {
            throw new EvalStudioException("The prompt is too long (at most " + MAX_PROMPT + " characters)");
        }
        List<String> chosen = models == null ? List.of() : models.stream().distinct().toList();
        if (chosen.isEmpty()) throw new EvalStudioException("Choose at least one model");
        if (chosen.size() > MAX_MODELS) throw new EvalStudioException("Choose at most " + MAX_MODELS + " models");
        String cleanExpected = expected == null || expected.isBlank() ? null : expected.strip();

        List<Answer> answers = new ArrayList<>();
        for (String model : chosen) {           // one after another, like runs, to keep memory use low
            answers.add(askOne(model, cleanPrompt, cleanExpected));
        }
        return new Result(cleanPrompt, cleanExpected, List.copyOf(answers));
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
