package com.example.demo.evaluation.scoring;

import java.util.Locale;

/** Normalizes answers so "Stack.", "**stack**" and " STACK " all compare equal. */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    public static String normalize(String text) {
        if (text == null) return "";
        String s = text.replace("**", "").replace("`", "").strip().toLowerCase(Locale.ROOT);
        s = s.replaceAll("\\s+", " ");
        while (!s.isEmpty() && ".!;\"'".indexOf(s.charAt(s.length() - 1)) >= 0) {
            s = s.substring(0, s.length() - 1).strip();
        }
        while (!s.isEmpty() && "\"'".indexOf(s.charAt(0)) >= 0) {
            s = s.substring(1).strip();
        }
        return s;
    }
}
