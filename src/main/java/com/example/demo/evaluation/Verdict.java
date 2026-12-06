package com.example.demo.evaluation;

public enum Verdict {
    PASS, FAIL, NEEDS_REVIEW;

    public String getLabel() {
        return this == NEEDS_REVIEW ? "NEEDS REVIEW" : name();
    }
}
