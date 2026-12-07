package com.example.demo.analytics;

import com.example.demo.dataset.Question;
import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.ModelResponseRepository;
import com.example.demo.evaluation.RunStatus;
import com.example.demo.evaluation.Verdict;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only calculations over saved responses. Uses final (human-reviewed) verdicts. */
@Service
public class AnalyticsService {

    private final ModelResponseRepository responses;

    public AnalyticsService(ModelResponseRepository responses) {
        this.responses = responses;
    }

    @Transactional(readOnly = true)
    public RunSummary summarize(Long runId) {
        return summarize(responses.findForRun(runId));
    }

    /** Pure function over a list, so it is easy to unit test. */
    public static RunSummary summarize(List<ModelResponse> list) {
        Map<String, List<ModelResponse>> byModel = groupByModel(list);

        List<ModelSummary> models = byModel.entrySet().stream()
            .map(e -> modelSummary(e.getKey(), e.getValue()))
            .toList();

        List<String> categories = list.stream().map(r -> r.getQuestion().getCategory())
            .distinct().sorted().toList();

        Map<String, Map<String, Double>> categoryRates = new LinkedHashMap<>();
        byModel.forEach((model, rows) -> {
            Map<String, Double> rates = new LinkedHashMap<>();
            for (String category : categories) {
                List<ModelResponse> inCategory = rows.stream()
                    .filter(r -> r.getQuestion().getCategory().equals(category)).toList();
                rates.put(category, passRate(inCategory));
            }
            categoryRates.put(model, rates);
        });

        int review = (int) list.stream().filter(r -> r.getFinalVerdict() == Verdict.NEEDS_REVIEW).count();
        return new RunSummary(models, categories, categoryRates, list.size(), review);
    }

    static ModelSummary modelSummary(String model, List<ModelResponse> rows) {
        int passed = count(rows, Verdict.PASS);
        int failed = count(rows, Verdict.FAIL);
        int review = count(rows, Verdict.NEEDS_REVIEW);
        int errors = (int) rows.stream().filter(r -> r.getErrorMessage() != null).count();
        double avgScore = rows.stream().mapToDouble(ModelResponse::getOverallScore).average().orElse(0) * 100;
        double avgLatency = rows.stream().mapToLong(ModelResponse::getLatencyMs).average().orElse(0);
        return new ModelSummary(model, rows.size(), passed, failed, review, errors, passRate(rows), avgScore, avgLatency);
    }

    @Transactional(readOnly = true)
    public List<Disagreement> disagreements(Long runId) {
        Map<Long, Question> questions = new LinkedHashMap<>();
        Map<Long, Map<String, ModelResponse>> byQuestion = new LinkedHashMap<>();
        for (ModelResponse r : responses.findForRun(runId)) {
            questions.putIfAbsent(r.getQuestion().getId(), r.getQuestion());
            byQuestion.computeIfAbsent(r.getQuestion().getId(), q -> new TreeMap<>()).put(r.getModelName(), r);
        }
        return byQuestion.entrySet().stream()
            .filter(e -> e.getValue().size() > 1)
            .filter(e -> e.getValue().values().stream().map(ModelResponse::getFinalVerdict).distinct().count() > 1)
            .map(e -> new Disagreement(questions.get(e.getKey()), e.getValue()))
            .toList();
    }

    /** Model Arena: two models on the questions both answered in completed runs (or in one run). */
    @Transactional(readOnly = true)
    public HeadToHead headToHead(String modelA, String modelB, Long runId) {
        return HeadToHead.of(modelA, modelB,
            responses.findForModels(List.of(modelA, modelB), RunStatus.COMPLETED, runId));
    }

    /** All completed runs together, best model first. */
    @Transactional(readOnly = true)
    public List<LeaderboardEntry> leaderboard() {
        return responses.leaderboardRows(Verdict.PASS, RunStatus.COMPLETED).stream()
            .map(row -> {
                long total = ((Number) row[1]).longValue();
                long passed = row[2] == null ? 0 : ((Number) row[2]).longValue();
                return new LeaderboardEntry((String) row[0], total,
                    total == 0 ? 0 : 100.0 * passed / total,
                    row[3] == null ? 0 : ((Number) row[3]).doubleValue() * 100,
                    row[4] == null ? 0 : ((Number) row[4]).doubleValue());
            })
            .sorted(Comparator.comparingDouble(LeaderboardEntry::passRate).reversed())
            .toList();
    }

    private static Map<String, List<ModelResponse>> groupByModel(List<ModelResponse> list) {
        return list.stream().collect(Collectors.groupingBy(ModelResponse::getModelName,
            LinkedHashMap::new, Collectors.toList()));
    }

    private static int count(List<ModelResponse> rows, Verdict verdict) {
        return (int) rows.stream().filter(r -> r.getFinalVerdict() == verdict).count();
    }

    private static double passRate(List<ModelResponse> rows) {
        return rows.isEmpty() ? 0 : 100.0 * count(rows, Verdict.PASS) / rows.size();
    }
}
