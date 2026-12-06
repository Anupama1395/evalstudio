package com.example.demo.metrics;

public interface ScoringStrategy {
    double score(String expected, String actual);
}
