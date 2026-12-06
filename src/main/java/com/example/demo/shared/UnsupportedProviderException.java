package com.example.demo.shared;

public class UnsupportedProviderException extends EvalStudioException {
    public UnsupportedProviderException(String name) {
        super("Unsupported model provider: " + name);
    }
}
