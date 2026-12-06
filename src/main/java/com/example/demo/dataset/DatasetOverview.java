package com.example.demo.dataset;

import java.time.LocalDateTime;

/** Read-only row for the dataset list page. */
public record DatasetOverview(
    Long id,
    String name,
    String description,
    String sourceFileName,
    LocalDateTime createdAt,
    Integer questionCount
) {}
