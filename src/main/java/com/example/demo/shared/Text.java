package com.example.demo.shared;

/** Small string helpers shared by several modules. */
public final class Text {

    private Text() {
    }

    public static String truncate(String value, int max) {
        if (value == null || value.length() <= max) return value;
        return value.substring(0, Math.max(0, max - 15)) + "\n...[truncated]";
    }

    public static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
