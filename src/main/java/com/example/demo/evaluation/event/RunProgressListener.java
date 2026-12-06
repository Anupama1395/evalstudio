package com.example.demo.evaluation.event;

import com.example.demo.evaluation.RunRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Design pattern: Observer (concrete observer).
 * The pipeline publishes events without knowing who listens; this observer keeps the
 * run's progress counter up to date for the live progress bar.
 */
@Component
public class RunProgressListener {

    private final RunRepository runs;

    public RunProgressListener(RunRepository runs) {
        this.runs = runs;
    }

    @EventListener
    public void on(ResponseEvaluatedEvent event) {
        runs.incrementCompleted(event.runId());
    }
}
