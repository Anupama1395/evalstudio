package com.example.demo.evaluation.scoring;

/**
 * Design pattern: Strategy.
 * A family of interchangeable text-comparison algorithms, each returning a score from 0 to 1.
 */
public interface ScoringStrategy {
    double score(String expected, String actual);
}
