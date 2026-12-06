package com.example.demo.shared;

/** Base class for expected, user-facing EvalStudio errors. */
public class EvalStudioException extends RuntimeException {
    public EvalStudioException(String message) {
        super(message);
    }

    public EvalStudioException(String message, Throwable cause) {
        super(message, cause);
    }
}
