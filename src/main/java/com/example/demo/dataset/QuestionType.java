package com.example.demo.dataset;

public enum QuestionType {
    SHORT_ANSWER("Short answer"),
    MULTIPLE_CHOICE("Multiple choice"),
    CODE_PYTHON("Python code"),
    OPEN_ENDED("Open-ended (LLM judge)");

    private final String label;

    QuestionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
