package com.example.demo.evaluation.scoring;

import java.util.regex.Pattern;

/** 1.0 when the expected answer appears as a whole phrase inside a longer answer. */
public class ContainsMatch implements ScoringStrategy {

    @Override
    public double score(String expected, String actual) {
        String e = TextNormalizer.normalize(expected);
        String a = TextNormalizer.normalize(actual);
        if (e.isEmpty()) return 0.0;
        Pattern phrase = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(e) + "(?![a-z0-9])");
        return phrase.matcher(a).find() ? 1.0 : 0.0;
    }
}
