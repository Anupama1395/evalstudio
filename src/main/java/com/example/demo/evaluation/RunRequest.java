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
    private final String name;

    private RunRequest(Builder b) {
        this.datasetId = b.datasetId;
        this.models = List.copyOf(b.models);
        this.sampleSize = b.sampleSize;
        this.useCache = b.useCache;
        this.name = b.name;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long datasetId() { return datasetId; }
    public List<String> models() { return models; }
    public Integer sampleSize() { return sampleSize; }
    public boolean useCache() { return useCache; }
    public String name() { return name; }

    public static final class Builder {
        private Long datasetId;
        private List<String> models = List.of();
        private Integer sampleSize;
        private boolean useCache;
        private String name;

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

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public RunRequest build() {
            if (datasetId == null) throw new IllegalArgumentException("Choose a dataset");
            if (models.isEmpty()) throw new IllegalArgumentException("Choose at least one model");
            if (sampleSize != null && sampleSize < 1) throw new IllegalArgumentException("Sample size must be at least 1");
            return new RunRequest(this);
        }
    }
}
