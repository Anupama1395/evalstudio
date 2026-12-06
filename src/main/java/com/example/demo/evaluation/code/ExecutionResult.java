package com.example.demo.evaluation.code;

public record ExecutionResult(Status status, int exitCode, String output, long durationMs) {

    public enum Status { PASSED, FAILED, TIMEOUT, ERROR }
}
