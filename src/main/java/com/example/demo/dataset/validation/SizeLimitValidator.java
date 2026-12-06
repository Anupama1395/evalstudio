package com.example.demo.dataset.validation;

import com.example.demo.dataset.parse.QuestionRow;
import java.util.List;

/** Rejects empty files and files that are too large to evaluate locally. */
public class SizeLimitValidator extends RowValidator {

    public static final int MAX_QUESTIONS = 5000;

    @Override
    protected boolean check(List<QuestionRow> rows, List<String> problems) {
        if (rows.isEmpty()) {
            problems.add("The file contains no questions");
            return false;
        }
        if (rows.size() > MAX_QUESTIONS) {
            problems.add("The file has " + rows.size() + " questions; the limit is " + MAX_QUESTIONS);
            return false;
        }
        return true;
    }
}
