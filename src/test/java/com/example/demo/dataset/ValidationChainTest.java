package com.example.demo.dataset;

import com.example.demo.dataset.parse.QuestionRow;
import com.example.demo.dataset.validation.ValidationChain;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ValidationChainTest {

    private static QuestionRow row(int line, String id, String type, String prompt, String expected,
                                   String choices, String tests) {
        return new QuestionRow(line, id, "general", type, prompt, expected, choices, tests);
    }

    private List<String> validate(QuestionRow... rows) {
        List<String> problems = new ArrayList<>();
        ValidationChain.standard().validate(List.of(rows), problems);
        return problems;
    }

    @Test
    void validRowsHaveNoProblems() {
        assertTrue(validate(
            row(2, "Q1", "SHORT_ANSWER", "p", "x", null, null),
            row(3, "Q2", "MULTIPLE_CHOICE", "p", "b", "one|two", null),
            row(4, "Q3", "CODE_PYTHON", "p", null, null, "assert True")).isEmpty());
    }

    @Test
    void missingFieldsStopTheChain() {
        List<String> problems = validate(row(2, "Q1", "NOT_A_TYPE", null, null, null, null));
        assertEquals(List.of("Line 2 (Q1): missing 'prompt'"), problems);
    }

    @Test
    void duplicateIdsAreReported() {
        List<String> problems = validate(
            row(2, "Q1", "SHORT_ANSWER", "p", "x", null, null),
            row(3, "Q1", "SHORT_ANSWER", "p", "y", null, null));
        assertTrue(problems.getFirst().contains("duplicate id, first used on line 2"));
    }

    @Test
    void typeSpecificRules() {
        List<String> problems = validate(
            row(2, "A", "SHORT_ANSWER", "p", null, null, null),
            row(3, "B", "MULTIPLE_CHOICE", "p", "E", "one|two", null),
            row(4, "C", "CODE_PYTHON", "p", null, null, null),
            row(5, "D", "ESSAY", "p", null, null, null));
        assertEquals(4, problems.size());
    }

    @Test
    void emptyFileIsRejected() {
        assertEquals(List.of("The file contains no questions"), validate());
    }
}
