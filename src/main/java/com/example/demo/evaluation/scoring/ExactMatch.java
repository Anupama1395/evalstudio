package com.example.demo.evaluation.scoring;

/** 1.0 when the normalized answer equals the normalized expected answer. */
public class ExactMatch implements ScoringStrategy {

    @Override
    public double score(String expected, String actual) {
        return TextNormalizer.normalize(expected).equals(TextNormalizer.normalize(actual)) ? 1.0 : 0.0;
    }
}
