package com.example.demo.analytics;

import com.example.demo.dataset.Question;
import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.Verdict;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Two models compared on the questions both of them answered (the Model Arena).
 * A model wins a question when its final verdict is PASS and the other model's is not.
 */
public record HeadToHead(String modelA, String modelB, List<Match> matches, Side a, Side b,
                         int bothPass, int bothMiss, List<CategoryTally> categories) {

    public enum Outcome { A_WINS, B_WINS, BOTH_PASS, BOTH_MISS }

    public record Match(Question question, ModelResponse a, ModelResponse b, Outcome outcome) {
        public boolean decisive() {
            return outcome == Outcome.A_WINS || outcome == Outcome.B_WINS;
        }
    }

    /** One model's record in the comparison. */
    public record Side(String model, int wins, double passRate, double averageScore, double averageLatencyMs) {}

    public record CategoryTally(String category, int aWins, int bWins, int ties) {
        public int total() { return aWins + bWins + ties; }
    }

    public int total() { return matches.size(); }

    public int ties() { return bothPass + bothMiss; }

    public boolean isEmpty() { return matches.isEmpty(); }

    /** The model with more wins, or null for a draw. */
    public String leader() {
        return a.wins() == b.wins() ? null : a.wins() > b.wins() ? modelA : modelB;
    }

    public List<Match> decisive() {
        return matches.stream().filter(Match::decisive).toList();
    }

    /**
     * Pure function over saved responses, so it is easy to unit test. When a model answered the
     * same question more than once (several runs), its latest answer is used.
     */
    public static HeadToHead of(String modelA, String modelB, List<ModelResponse> responses) {
        Map<Long, ModelResponse> latestA = latestByQuestion(modelA, responses);
        Map<Long, ModelResponse> latestB = latestByQuestion(modelB, responses);

        List<Match> matches = new ArrayList<>();
        for (Map.Entry<Long, ModelResponse> entry : latestA.entrySet()) {
            ModelResponse b = latestB.get(entry.getKey());
            if (b != null) {
                ModelResponse a = entry.getValue();
                matches.add(new Match(a.getQuestion(), a, b, outcome(a, b)));
            }
        }
        matches.sort(Comparator.comparing((Match m) -> m.question().getCategory())
            .thenComparing(m -> m.question().getExternalId()));

        Map<String, int[]> perCategory = new LinkedHashMap<>();
        int aWins = 0, bWins = 0, bothPass = 0, bothMiss = 0;
        for (Match m : matches) {
            int[] t = perCategory.computeIfAbsent(m.question().getCategory(), c -> new int[3]);
            switch (m.outcome()) {
                case A_WINS -> { aWins++; t[0]++; }
                case B_WINS -> { bWins++; t[1]++; }
                case BOTH_PASS -> { bothPass++; t[2]++; }
                case BOTH_MISS -> { bothMiss++; t[2]++; }
            }
        }
        List<CategoryTally> categories = perCategory.entrySet().stream()
            .map(e -> new CategoryTally(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
            .toList();

        return new HeadToHead(modelA, modelB, List.copyOf(matches),
            side(modelA, aWins, matches.stream().map(Match::a).toList()),
            side(modelB, bWins, matches.stream().map(Match::b).toList()),
            bothPass, bothMiss, categories);
    }

    private static Map<Long, ModelResponse> latestByQuestion(String model, List<ModelResponse> responses) {
        Map<Long, ModelResponse> latest = new LinkedHashMap<>();
        responses.stream()
            .filter(r -> r.getModelName().equals(model))
            .sorted(Comparator.comparing(ModelResponse::getId, Comparator.nullsFirst(Comparator.naturalOrder())))
            .forEach(r -> latest.put(r.getQuestion().getId(), r));
        return latest;
    }

    private static Outcome outcome(ModelResponse a, ModelResponse b) {
        boolean aPass = a.getFinalVerdict() == Verdict.PASS;
        boolean bPass = b.getFinalVerdict() == Verdict.PASS;
        if (aPass && bPass) return Outcome.BOTH_PASS;
        if (aPass) return Outcome.A_WINS;
        if (bPass) return Outcome.B_WINS;
        return Outcome.BOTH_MISS;
    }

    private static Side side(String model, int wins, List<ModelResponse> answers) {
        double passRate = answers.isEmpty() ? 0
            : 100.0 * answers.stream().filter(r -> r.getFinalVerdict() == Verdict.PASS).count() / answers.size();
        double score = answers.stream().mapToDouble(ModelResponse::getOverallScore).average().orElse(0) * 100;
        double latency = answers.stream().mapToLong(ModelResponse::getLatencyMs).average().orElse(0);
        return new Side(model, wins, passRate, score, latency);
    }
}
