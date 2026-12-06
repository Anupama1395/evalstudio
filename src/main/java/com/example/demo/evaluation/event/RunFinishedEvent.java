package com.example.demo.evaluation.event;

import com.example.demo.evaluation.RunStatus;

/** Published when a run completes, fails or is cancelled (Observer pattern). */
public record RunFinishedEvent(Long runId, String runName, RunStatus status, String errorMessage) {}
