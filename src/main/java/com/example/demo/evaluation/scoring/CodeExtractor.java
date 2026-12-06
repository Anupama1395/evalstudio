package com.example.demo.evaluation.scoring;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pulls Python code out of a model answer (a ```python block, or bare code). */
public final class CodeExtractor {

    private static final Pattern FENCED = Pattern.compile("```(?:python|py)?[ \\t]*\\R(.*?)```", Pattern.DOTALL);

    private CodeExtractor() {
    }

    public static Optional<String> extract(String answer) {
        if (answer == null || answer.isBlank()) return Optional.empty();
        Matcher m = FENCED.matcher(answer);
        if (m.find()) {
            String code = m.group(1).strip();
            return code.isEmpty() ? Optional.empty() : Optional.of(code);
        }
        String text = answer.strip();
        if (text.contains("def ") || text.startsWith("import ") || text.startsWith("from ")) {
            return Optional.of(text);
        }
        return Optional.empty();
    }
}
