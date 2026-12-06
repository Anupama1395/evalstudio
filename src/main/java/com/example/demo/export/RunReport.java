package com.example.demo.export;

import com.example.demo.analytics.RunSummary;
import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.ModelResponse;
import java.time.LocalDateTime;
import java.util.List;

/** Everything an exporter needs, assembled with a Builder. */
public final class RunReport {

    private final EvaluationRun run;
    private final String datasetName;
    private final RunSummary summary;
    private final List<ModelResponse> responses;
    private final LocalDateTime generatedAt;

    private RunReport(Builder b) {
        this.run = b.run;
        this.datasetName = b.datasetName;
        this.summary = b.summary;
        this.responses = List.copyOf(b.responses);
        this.generatedAt = b.generatedAt != null ? b.generatedAt : LocalDateTime.now();
    }

    public static Builder builder() {
        return new Builder();
    }

    public EvaluationRun run() { return run; }
    public String datasetName() { return datasetName; }
    public RunSummary summary() { return summary; }
    public List<ModelResponse> responses() { return responses; }
    public LocalDateTime generatedAt() { return generatedAt; }

    public static final class Builder {
        private EvaluationRun run;
        private String datasetName;
        private RunSummary summary;
        private List<ModelResponse> responses = List.of();
        private LocalDateTime generatedAt;

        public Builder run(EvaluationRun run) { this.run = run; return this; }
        public Builder datasetName(String name) { this.datasetName = name; return this; }
        public Builder summary(RunSummary summary) { this.summary = summary; return this; }
        public Builder responses(List<ModelResponse> responses) { this.responses = responses; return this; }
        public Builder generatedAt(LocalDateTime time) { this.generatedAt = time; return this; }

        public RunReport build() {
            if (run == null) throw new IllegalArgumentException("A report needs a run");
            if (summary == null) throw new IllegalArgumentException("A report needs a summary");
            return new RunReport(this);
        }
    }
}
