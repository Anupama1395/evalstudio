package com.example.demo.analytics;

public record LeaderboardEntry(String model, long responses, double passRate, double averageScore,
                               double averageLatencyMs) {}
