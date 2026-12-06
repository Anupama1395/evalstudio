package com.example.demo.model;

public record EvaluationCase(
    String id,
    String prompt,
    String expectedAnswer
) {}
