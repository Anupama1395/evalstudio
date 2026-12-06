package com.example.demo.evaluation;

import com.example.demo.dataset.EvaluationCase;
import java.util.List;

/** Design pattern: Builder. Validates the request before it is created. */
public class EvaluationRequest {

    private final String provider;
    private final List<EvaluationCase> cases;

    private EvaluationRequest(Builder builder) {
        this.provider = builder.provider;
        this.cases = List.copyOf(builder.cases);
    }

    public String getProvider() {
        return provider;
    }

    public List<EvaluationCase> getCases() {
        return cases;
    }

    public static class Builder {

        private String provider = "mock";
        private List<EvaluationCase> cases = List.of();

        public Builder provider(String provider) {
            this.provider = provider;
            return this;
        }

        public Builder cases(List<EvaluationCase> cases) {
            this.cases = cases;
            return this;
        }

        public EvaluationRequest build() {
            if (cases.isEmpty()) {
                throw new IllegalArgumentException("Evaluation dataset cannot be empty");
            }
            return new EvaluationRequest(this);
        }
    }
}
