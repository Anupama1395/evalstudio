package com.example.demo.evaluation;

import java.util.List;

/**
 * Design pattern: Builder.
 * A run has several optional settings; the builder gives readable construction and
 * validates everything in build(), so an invalid RunRequest can never exist.
 * (Evolved from the original EvaluationRequest.Builder.)
 */
public final class RunRequest {

    private final Long datasetId;
    private final List<String> models;
    private final Integer sampleSize;
    private final boolean useCache;
    private final boolean parallelModels;
    private final String name;
    private final String judgeModel;
    private final String judgeRubric;
    private final String judgeInstructions;

    private RunRequest(Builder b) {
        this.datasetId = b.datasetId;
        this.models = List.copyOf(b.models);
        this.sampleSize = b.sampleSize;
        this.useCache = b.useCache;
        this.parallelModels = b.parallelModels;
        this.name = b.name;
        this.judgeModel = b.judgeModel;
        this.judgeRubric = b.judgeRubric;
        this.judgeInstructions = b.judgeInstructions;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long datasetId() { return datasetId; }
    public List<String> models() { return models; }
    public Integer sampleSize() { return sampleSize; }
    public boolean useCache() { return useCache; }
    public boolean parallelModels() { return parallelModels; }
    public String name() { return name; }
    /** Blank means no judge: OPEN_ENDED answers then go to human review. */
    public String judgeModel() { return judgeModel; }
    public String judgeRubric() { return judgeRubric; }
    public String judgeInstructions() { return judgeInstructions; }

    public static final class Builder {
        private Long datasetId;
        private List<String> models = List.of();
        private Integer sampleSize;
        private boolean useCache;
        private boolean parallelModels;
        private String name;
        private String judgeModel;
        private String judgeRubric;
        private String judgeInstructions;

        public Builder dataset(Long datasetId) {
            this.datasetId = datasetId;
            return this;
        }

        public Builder models(List<String> models) {
            this.models = models == null ? List.of() : models.stream().filter(m -> m != null && !m.isBlank()).distinct().toList();
            return this;
        }

        public Builder sampleSize(Integer sampleSize) {
            this.sampleSize = sampleSize;
            return this;
        }

        public Builder useCache(boolean useCache) {
            this.useCache = useCache;
            return this;
        }

        public Builder parallelModels(boolean parallelModels) {
            this.parallelModels = parallelModels;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder judge(String model, String rubric, String instructions) {
            this.judgeModel = model == null || model.isBlank() ? null : model.strip();
            this.judgeRubric = rubric == null || rubric.isBlank() ? null : rubric.strip();
            this.judgeInstructions = instructions == null || instructions.isBlank() ? null : instructions.strip();
            return this;
        }

        public RunRequest build() {
            if (datasetId == null) throw new IllegalArgumentException("Choose a dataset");
            if (models.isEmpty()) throw new IllegalArgumentException("Choose at least one model");
            if (sampleSize != null && sampleSize < 1) throw new IllegalArgumentException("Sample size must be at least 1");
            if (judgeInstructions != null && judgeInstructions.length() > 500) {
                throw new IllegalArgumentException("Judge instructions must be at most 500 characters");
            }
            return new RunRequest(this);
        }
    }
}
