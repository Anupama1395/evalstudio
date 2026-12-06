package com.example.demo.dataset.validation;

import com.example.demo.dataset.parse.QuestionRow;
import java.util.List;

/** Every row needs an id, a type and a prompt. */
public class RequiredFieldsValidator extends RowValidator {

    @Override
    protected boolean check(List<QuestionRow> rows, List<String> problems) {
        int before = problems.size();
        for (QuestionRow row : rows) {
            if (blank(row.id())) problems.add(at(row) + "missing 'id'");
            if (blank(row.type())) problems.add(at(row) + "missing 'type'");
            if (blank(row.prompt())) problems.add(at(row) + "missing 'prompt'");
            if (row.prompt() != null && row.prompt().length() > 10000) {
                problems.add(at(row) + "prompt is longer than 10000 characters");
            }
        }
        return problems.size() == before;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
