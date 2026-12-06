package com.example.demo.web;

import com.example.demo.analytics.LeaderboardEntry;
import com.example.demo.analytics.RunSummary;
import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.inference.ProviderInfo;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Small JSON endpoints used by the page JavaScript (progress polling and charts). */
@RestController
@RequestMapping("/api")
public class ApiController {

    private final EvalStudioFacade studio;

    public ApiController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    public record Progress(Long runId, String status, int completed, int total, int percent, boolean finished,
                           String duration) {}

    @GetMapping("/runs/{id}/progress")
    public Progress progress(@PathVariable Long id) {
        EvaluationRun run = studio.run(id);
        return new Progress(run.getId(), run.getStatus().name(), run.getCompletedTasks(), run.getTotalTasks(),
            run.getProgressPercent(), run.getStatus().isFinished(), run.getDurationText());
    }

    @GetMapping("/runs/{id}/summary")
    public RunSummary summary(@PathVariable Long id) {
        return studio.summary(id);
    }

    @GetMapping("/leaderboard")
    public List<LeaderboardEntry> leaderboard() {
        return studio.leaderboard();
    }

    @GetMapping("/providers")
    public List<ProviderInfo> providers() {
        return studio.providers();
    }
}
