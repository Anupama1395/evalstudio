package com.example.demo.dataset.parse;

/** One raw row from an uploaded file, before validation. "line" is used in error messages. */
public record QuestionRow(
    int line,
    String id,
    String category,
    String type,
    String prompt,
    String expectedAnswer,
    String choices,
    String testCode
) {}
