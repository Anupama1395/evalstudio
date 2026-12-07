package com.example.demo.web;

import com.example.demo.activity.ActivityEntry;
import com.example.demo.activity.ActivityLogListener;
import com.example.demo.analytics.AnalyticsService;
import com.example.demo.analytics.Disagreement;
import com.example.demo.analytics.HeadToHead;
import com.example.demo.analytics.LeaderboardEntry;
import com.example.demo.analytics.RunSummary;
import com.example.demo.dataset.*;
import com.example.demo.evaluation.*;
import com.example.demo.evaluation.judge.JudgeRubric;
import com.example.demo.evaluation.judge.RubricCatalog;
import com.example.demo.evaluation.playground.PlaygroundService;
import com.example.demo.export.ExportService;
import com.example.demo.inference.ProviderInfo;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.review.ReviewDecision;
import com.example.demo.review.ReviewService;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Design pattern: Facade.
 *
 * Controllers talk only to this class. It hides the six modules behind one small,
 * use-case-shaped API, so the web layer does not depend on module internals and each
 * module's services can change without touching controllers.
 */
@Service
public class EvalStudioFacade {

    private final DatasetService datasets;
    private final RunService runs;
    private final ProviderRegistry providers;
    private final ReviewService review;
    private final AnalyticsService analytics;
    private final ExportService exports;
    private final ActivityLogListener activity;
    private final RubricCatalog rubrics;
    private final PlaygroundService playground;

    public EvalStudioFacade(DatasetService datasets, RunService runs, ProviderRegistry providers,
                            ReviewService review, AnalyticsService analytics, ExportService exports,
                            ActivityLogListener activity, RubricCatalog rubrics,
                            PlaygroundService playground) {
        this.datasets = datasets;
        this.runs = runs;
        this.providers = providers;
        this.review = review;
        this.analytics = analytics;
        this.exports = exports;
        this.activity = activity;
        this.rubrics = rubrics;
        this.playground = playground;
    }

    // ---- Dashboard
    public record DashboardStats(long datasets, long runs, long responses, long pendingReview, long decisions) {}

    public DashboardStats stats() {
        return new DashboardStats(datasets.count(), runs.countRuns(), runs.countResponses(),
            review.pendingCount(), review.decisionCount());
    }

    public long pendingReviewCount() { return review.pendingCount(); }

    public List<ActivityEntry> recentActivity() { return activity.recent(); }
    public List<LeaderboardEntry> leaderboard() { return analytics.leaderboard(); }

    // ---- Datasets
    public List<DatasetOverview> datasetOverviews() { return datasets.overviews(); }
    public Dataset dataset(Long id) { return datasets.get(id); }
    public List<Question> questions(Long datasetId, String category, QuestionType type) {
        return datasets.questions(datasetId, category, type);
    }
    public List<String> categories(Long datasetId) {
        return datasets.questions(datasetId).stream().map(Question::getCategory).distinct().sorted().toList();
    }
    public Dataset importDataset(String name, String description, String fileName, String content) {
        return datasets.importDataset(name, description, fileName, content);
    }
    public String sampleFile(String fileName) { return datasets.readSample(fileName); }

    // ---- Models and runs
    public List<ProviderInfo> providers() { return providers.providers(); }
    public List<JudgeRubric> rubrics() { return rubrics.all(); }
    public boolean ollamaRunning() { return providers.ollamaRunning(); }
    public PlaygroundService.Result askPlayground(String prompt, String expected, List<String> models, boolean parallel) {
        return playground.ask(prompt, expected, models, parallel);
    }

    public int maxParallelModels() {
        return playground.maxParallel();
    }

    public EvaluationRun startRun(Long datasetId, List<String> models, Integer sampleSize, boolean useCache,
                                  String name) {
        return startRun(datasetId, models, sampleSize, useCache, false, name, null, null, null);
    }

    public EvaluationRun startRun(Long datasetId, List<String> models, Integer sampleSize, boolean useCache,
                                  boolean parallelModels, String name, String judgeModel, String judgeRubric,
                                  String judgeInstructions) {
        RunRequest request = RunRequest.builder()
            .dataset(datasetId)
            .models(models)
            .sampleSize(sampleSize)
            .useCache(useCache)
            .parallelModels(parallelModels)
            .name(name)
            .judge(judgeModel, judgeRubric, judgeInstructions)
            .build();
        return runs.startRun(request);
    }

    public RunStatus.CancelAction cancelRun(Long id) { return runs.cancel(id); }
    public EvaluationRun run(Long id) { return runs.get(id); }
    public List<EvaluationRun> allRuns() { return runs.all(); }
    public List<EvaluationRun> recentRuns() { return runs.recent(); }
    public List<EvaluationRun> completedRuns() { return runs.completed(); }
    public List<ModelResponse> responses(Long runId) { return runs.responses(runId); }
    public ModelResponse response(Long responseId) { return runs.response(responseId); }
    public RunSummary summary(Long runId) { return analytics.summarize(runId); }
    public List<Disagreement> disagreements(Long runId) { return analytics.disagreements(runId); }
    public HeadToHead headToHead(String modelA, String modelB, Long runId) { return analytics.headToHead(modelA, modelB, runId); }

    // ---- Review
    public List<ModelResponse> reviewQueue(Long runId) { return review.queue(runId); }
    public String decide(Long responseId, Verdict verdict, String note) { return review.decide(responseId, verdict, note); }
    public Optional<String> undoLastReview() { return review.undoLast(); }
    public Optional<String> lastReviewAction() { return review.lastAction(); }
    public List<ReviewDecision> decisions(Long responseId) { return review.decisions(responseId); }

    // ---- Export
    public ExportService.ExportedFile export(Long runId, String format) { return exports.export(runId, format); }
}
