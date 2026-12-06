package com.example.demo.evaluation.scoring;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CodeExtractorTest {

    @Test
    void extractsFencedPythonBlock() {
        String answer = "Here you go:\n```python\ndef add(a, b):\n    return a + b\n```\nHope it helps";
        assertEquals("def add(a, b):\n    return a + b", CodeExtractor.extract(answer).orElseThrow());
    }

    @Test
    void acceptsBareCode() {
        assertTrue(CodeExtractor.extract("def f():\n    return 1").isPresent());
    }

    @Test
    void proseIsNotCode() {
        assertTrue(CodeExtractor.extract("Split the sentence and reverse it.").isEmpty());
    }
}
