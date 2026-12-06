package com.example.demo.evaluation;

import com.example.demo.shared.EvalStudioProperties;
import org.springframework.stereotype.Component;

/** Turns a score into PASS, FAIL or NEEDS_REVIEW using thresholds from application.properties. */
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

    public Verdict decide(ScoreResult result) {
        return result.needsReview() ? Verdict.NEEDS_REVIEW : decide(result.overallScore());
    }

    public double passThreshold() {
        return passThreshold;
    }

    public double failThreshold() {
        return failThreshold;
    }
}
