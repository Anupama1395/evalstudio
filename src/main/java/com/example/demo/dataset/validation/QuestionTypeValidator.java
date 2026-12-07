package com.example.demo.dataset.validation;

import com.example.demo.dataset.QuestionType;
import com.example.demo.dataset.parse.QuestionRow;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Checks that the type is known and that each type has the fields it needs. */
public class QuestionTypeValidator extends RowValidator {

    @Override
    protected boolean check(List<QuestionRow> rows, List<String> problems) {
        for (QuestionRow row : rows) {
            QuestionType type = parse(row.type());
            if (type == null) {
                problems.add(at(row) + "unknown type '" + row.type() + "'. Use SHORT_ANSWER, MULTIPLE_CHOICE, CODE_PYTHON or OPEN_ENDED");
                continue;
            }
            switch (type) {
                case SHORT_ANSWER -> {
                    if (isBlank(row.expectedAnswer())) problems.add(at(row) + "SHORT_ANSWER needs 'expected_answer'");
                }
                case MULTIPLE_CHOICE -> checkMultipleChoice(row, problems);
                case CODE_PYTHON -> {
                    if (isBlank(row.testCode())) problems.add(at(row) + "CODE_PYTHON needs 'test_code' with assert statements");
                }
                case OPEN_ENDED -> {
                    if (isBlank(row.expectedAnswer())) {
                        problems.add(at(row) + "OPEN_ENDED needs 'expected_answer' (a reference answer for the judge)");
                    }
                }
            }
        }
        return true;
    }

    private void checkMultipleChoice(QuestionRow row, List<String> problems) {
        long choices = row.choices() == null ? 0
            : Arrays.stream(row.choices().split("\\|")).filter(s -> !s.isBlank()).count();
        if (choices < 2) {
            problems.add(at(row) + "MULTIPLE_CHOICE needs at least 2 'choices' separated by |");
            return;
        }
        String expected = row.expectedAnswer() == null ? "" : row.expectedAnswer().strip().toUpperCase(Locale.ROOT);
        if (expected.length() != 1 || expected.charAt(0) < 'A' || expected.charAt(0) >= 'A' + choices) {
            problems.add(at(row) + "MULTIPLE_CHOICE 'expected_answer' must be a letter between A and "
                + (char) ('A' + choices - 1));
        }
    }

    public static QuestionType parse(String value) {
        if (value == null) return null;
        try {
            return QuestionType.valueOf(value.strip().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
