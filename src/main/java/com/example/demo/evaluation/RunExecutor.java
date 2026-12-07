package com.example.demo.evaluation;

import com.example.demo.dataset.DatasetService;
import com.example.demo.dataset.Question;
import com.example.demo.evaluation.event.RunFinishedEvent;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Runs evaluations in the background on a single worker thread, so the web request
 * returns immediately and runs never compete for the (small) local model's memory.
 */
@Component
public class RunExecutor {

    private static final Logger log = LoggerFactory.getLogger(RunExecutor.class);

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "evalstudio-runner");
        t.setDaemon(true);
        return t;
    });

    private final RunRepository runs;
    private final DatasetService datasets;
    private final EvaluationPipeline pipeline;
    private final CancellationRegistry cancellations;
    private final ApplicationEventPublisher events;

    public RunExecutor(RunRepository runs, DatasetService datasets, EvaluationPipeline pipeline,
                       CancellationRegistry cancellations, ApplicationEventPublisher events) {
        this.runs = runs;
        this.datasets = datasets;
        this.pipeline = pipeline;
        this.cancellations = cancellations;
        this.events = events;
    }

    public void submit(Long runId) {
        worker.submit(() -> execute(runId));
    }

    void execute(Long runId) {
        EvaluationRun run = runs.findById(runId).orElse(null);
        if (run == null) return;
        try {
            if (cancellations.isRequested(runId)) {
                finish(run, RunStatus.CANCELLED, null);
                return;
            }
            if (!runs.moveToRunning(runId, LocalDateTime.now())) {
                return; // no longer QUEUED: it was cancelled while waiting
            }
            List<Question> questions = datasets.questionsById(run.getQuestionIds());
            pipeline.execute(run, questions);
            finish(run, cancellations.isRequested(runId) ? RunStatus.CANCELLED : RunStatus.COMPLETED, null);
        } catch (RuntimeException e) {
            log.error("Run {} failed", runId, e);
            finish(run, RunStatus.FAILED, e.getMessage());
        } finally {
            cancellations.clear(runId);
        }
    }

    private void finish(EvaluationRun run, RunStatus status, String error) {
        if (runs.finish(run.getId(), status, LocalDateTime.now(), error)) {
            events.publishEvent(new RunFinishedEvent(run.getId(), run.getName(), status, error));
        }
    }

    /** Runs left RUNNING/QUEUED by a previous shutdown can never finish; mark them failed. */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterruptedRuns() {
        for (EvaluationRun run : runs.findByStatusIn(List.of(RunStatus.RUNNING, RunStatus.QUEUED))) {
            runs.finish(run.getId(), RunStatus.FAILED, LocalDateTime.now(),
                "Interrupted because the application was restarted");
        }
    }

    @PreDestroy
    public void shutdown() {
        worker.shutdownNow();
    }
}
