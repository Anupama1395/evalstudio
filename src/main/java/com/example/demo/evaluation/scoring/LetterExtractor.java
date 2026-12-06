package com.example.demo.evaluation.scoring;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the option letter in answers such as "B", "(C) 404", "Answer: B" or "Option D". */
public final class LetterExtractor {

    private static final Pattern LEADING = Pattern.compile("^\\s*\\(?([A-Ea-e])\\s*(?:[).:]|$)");
    private static final Pattern LABELLED = Pattern.compile(
        "(?:[Aa]nswer|[Oo]ption|[Cc]hoice)\\s*(?:is\\s*)?[:\\-]?\\s*\\(?([A-E])\\b");

    private LetterExtractor() {
    }

    public static Optional<String> extract(String answer, List<String> choices) {
        if (answer == null) return Optional.empty();
        String text = answer.replace("*", "").replace("`", "").strip();

        Matcher leading = LEADING.matcher(text);
        if (leading.find()) return Optional.of(leading.group(1).toUpperCase());

        Matcher labelled = LABELLED.matcher(text);
        if (labelled.find()) return Optional.of(labelled.group(1));

        // The model replied with the option text itself, e.g. "Merge sort".
        String normalized = TextNormalizer.normalize(text);
        for (int i = 0; i < choices.size(); i++) {
            if (TextNormalizer.normalize(choices.get(i)).equals(normalized)) {
                return Optional.of(String.valueOf((char) ('A' + i)));
            }
        }
        return Optional.empty();
    }
}
