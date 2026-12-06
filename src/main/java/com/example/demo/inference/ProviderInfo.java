package com.example.demo.inference;

/** What the UI shows about a model: whether it can be selected and why not. */
public record ProviderInfo(String name, String label, String kind, boolean available, String detail) {}
