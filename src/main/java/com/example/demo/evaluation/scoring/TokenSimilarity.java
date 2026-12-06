package com.example.demo.evaluation.scoring;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class TokenSimilarity implements ScoringStrategy {

    @Override
    public double score(String expected, String actual) {

        Set<String> a = tokens(expected);
        Set<String> b = tokens(actual);

        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);

        Set<String> union = new HashSet<>(a);
        union.addAll(b);

        return union.isEmpty() ? 1.0 :
            (double) intersection.size() / union.size();
    }

    private Set<String> tokens(String text) {
        Set<String> result = new HashSet<>(Arrays.asList(
            text.toLowerCase(Locale.ROOT).split("\\s+")));
        result.remove("");
        return result;
    }
}
