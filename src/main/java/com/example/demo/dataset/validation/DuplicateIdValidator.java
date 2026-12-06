package com.example.demo.dataset.validation;

import com.example.demo.dataset.parse.QuestionRow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Question ids must be unique inside one dataset. */
public class DuplicateIdValidator extends RowValidator {

    @Override
    protected boolean check(List<QuestionRow> rows, List<String> problems) {
        Map<String, Integer> firstLine = new HashMap<>();
        for (QuestionRow row : rows) {
            Integer seen = firstLine.putIfAbsent(row.id().strip(), row.line());
            if (seen != null) {
                problems.add(at(row) + "duplicate id, first used on line " + seen);
            }
        }
        return true;
    }
}
