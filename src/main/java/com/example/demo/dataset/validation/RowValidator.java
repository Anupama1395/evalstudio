package com.example.demo.dataset.validation;

import com.example.demo.dataset.parse.QuestionRow;
import java.util.List;

/**
 * Design pattern: Chain of Responsibility.
 *
 * Each validator checks one kind of problem and then passes the rows to the next link.
 * A validator can stop the chain (return false) when later checks would only produce
 * noise, for example when required fields are already missing.
 */
public abstract class RowValidator {

    private RowValidator next;

    /** Links the next validator and returns it, so chains read left to right. */
    public RowValidator linkWith(RowValidator next) {
        this.next = next;
        return next;
    }

    public final void validate(List<QuestionRow> rows, List<String> problems) {
        boolean proceed = check(rows, problems);
        if (proceed && next != null) {
            next.validate(rows, problems);
        }
    }

    /** Adds problems to the list; returns false to stop the chain. */
    protected abstract boolean check(List<QuestionRow> rows, List<String> problems);

    protected static String at(QuestionRow row) {
        return "Line " + row.line() + (row.id() != null ? " (" + row.id() + ")" : "") + ": ";
    }
}
