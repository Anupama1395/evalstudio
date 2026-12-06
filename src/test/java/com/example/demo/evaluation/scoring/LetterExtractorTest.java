package com.example.demo.evaluation.scoring;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LetterExtractorTest {

    private final List<String> choices = List.of("Quicksort", "Heapsort", "Merge sort", "Selection sort");

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "C|C",
        "(C) 404|C",
        "Answer: B|B",
        "The correct answer is D.|D",
        "**A**|A",
        "Option B|B",
        "Merge sort|C"
    })
    void findsTheLetter(String answer, String expected) {
        assertEquals(Optional.of(expected), LetterExtractor.extract(answer, choices));
    }

    @Test
    void noLetterInProse() {
        assertTrue(LetterExtractor.extract("I think it is HAVING", choices).isEmpty());
    }

    @Test
    void doesNotMistakeArticleForOption() {
        assertTrue(LetterExtractor.extract("A stable sort keeps equal keys in order", choices).isEmpty());
    }
}
