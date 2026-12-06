package com.example.demo.inference;

public class MockProvider implements LLMProvider {

    @Override
    public String generate(String prompt) {
        if (prompt.contains("LIFO")) return "Stack";
        if (prompt.contains("binary search")) return "O(log n)";
        if (prompt.contains("one instance")) return "Singleton";
        if (prompt.contains("SQL")) return "INSERT";
        if (prompt.contains("HTTP")) return "GET";
        return "Unknown";
    }
}
