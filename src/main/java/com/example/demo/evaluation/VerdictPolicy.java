package com.example.demo.evaluation;

import com.example.demo.shared.EvalStudioProperties;
import org.springframework.stereotype.Component;

/** Turns a 0..1 score into a verdict using configurable thresholds. */
@Component
public class VerdictPolicy {

    private final double passThreshold;
    private final double failThreshold;

    public VerdictPolicy(EvalStudioProperties properties) {
        this.passThreshold = properties.verdict().passThreshold();
        this.failThreshold = properties.verdict().failThreshold();
    }

    public Verdict decide(double score) {
        if (score >= passThreshold) return Verdict.PASS;
        if (score < failThreshold) return Verdict.FAIL;
        return Verdict.NEEDS_REVIEW;
    }
}
