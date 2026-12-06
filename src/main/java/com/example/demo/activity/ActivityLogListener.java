package com.example.demo.activity;

import com.example.demo.dataset.DatasetImportedEvent;
import com.example.demo.evaluation.event.RunFinishedEvent;
import com.example.demo.review.ReviewDecidedEvent;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Design pattern: Observer (concrete observer).
 * Listens to events from three different modules and records a human-readable activity
 * feed for the dashboard. None of the publishing modules know this class exists.
 */
@Component
public class ActivityLogListener {

    private final ActivityRepository activity;

    public ActivityLogListener(ActivityRepository activity) {
        this.activity = activity;
    }

    @EventListener
    public void on(DatasetImportedEvent e) {
        activity.save(new ActivityEntry("DATASET",
            "Imported dataset '" + e.name() + "' with " + e.questionCount() + " questions",
            "/datasets/" + e.datasetId()));
    }

    @EventListener
    public void on(RunFinishedEvent e) {
        String message = "Run '" + e.runName() + "' " + e.status().name().toLowerCase()
            + (e.errorMessage() != null ? ": " + e.errorMessage() : "");
        activity.save(new ActivityEntry("RUN", message, "/runs/" + e.runId()));
    }

    @EventListener
    public void on(ReviewDecidedEvent e) {
        activity.save(new ActivityEntry("REVIEW", e.description(),
            e.responseId() == null ? "/review" : "/responses/" + e.responseId()));
    }

    public List<ActivityEntry> recent() {
        return activity.findTop10ByOrderByCreatedAtDescIdDesc();
    }
}
