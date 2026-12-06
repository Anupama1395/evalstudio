package com.example.demo.evaluation.scoring;

public interface ScoringStrategy {
    double score(String expected, String actual);
}
