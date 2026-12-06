package com.example.demo.metrics;

public class ExactMatch implements ScoringStrategy {

    @Override
    public double score(String expected, String actual) {
        return expected.strip().equalsIgnoreCase(actual.strip())
            ? 1.0 : 0.0;
    }
}
