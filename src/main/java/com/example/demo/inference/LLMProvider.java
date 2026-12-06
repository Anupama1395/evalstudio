package com.example.demo.inference;

/** The one interface the rest of EvalStudio uses to talk to any language model. */
public interface LLMProvider {

    /** Unique name, e.g. "mock" or "ollama:llama3.2:3b". */
    String name();

    String generate(String prompt);
}
