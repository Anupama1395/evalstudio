package com.example.demo.dataset;

/** Published after a dataset is saved (Observer pattern, via Spring events). */
public record DatasetImportedEvent(Long datasetId, String name, int questionCount) {}
