package com.example.demo.dataset;

import com.example.demo.shared.EvalStudioException;
import java.util.List;

/** Thrown when an uploaded file cannot be imported; carries one message per problem. */
public class InvalidDatasetException extends EvalStudioException {

    private final List<String> problems;

    public InvalidDatasetException(List<String> problems) {
        super("The dataset has " + problems.size() + " problem" + (problems.size() == 1 ? "" : "s"));
        this.problems = List.copyOf(problems);
    }

    public InvalidDatasetException(String problem) {
        this(List.of(problem));
    }

    public List<String> getProblems() {
        return problems;
    }
}
