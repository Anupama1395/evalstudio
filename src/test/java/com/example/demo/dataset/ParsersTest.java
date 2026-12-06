package com.example.demo.dataset;

import com.example.demo.dataset.parse.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ParsersTest {

    @Test
    void csvHandlesQuotesCommasAndLineBreaks() {
        String csv = """
            id,category,type,prompt,expected_answer,choices,test_code
            Q1,net,SHORT_ANSWER,"Ordered, reliable ""delivery""?",TCP,,
            Q2,py,CODE_PYTHON,Write f,,,"assert f() == 1
            assert f() != 2"
            """;
        List<QuestionRow> rows = new CsvDatasetParser().parse(csv);
        assertEquals(2, rows.size());
        assertEquals("Ordered, reliable \"delivery\"?", rows.get(0).prompt());
        assertEquals("assert f() == 1\nassert f() != 2", rows.get(1).testCode());
        assertEquals(2, rows.get(0).line());
    }

    @Test
    void csvWithoutPromptColumnIsRejected() {
        InvalidDatasetException e = assertThrows(InvalidDatasetException.class,
            () -> new CsvDatasetParser().parse("id,type\nQ1,SHORT_ANSWER\n"));
        assertTrue(e.getProblems().getFirst().contains("prompt"));
    }

    @Test
    void jsonArrayWithChoiceList() {
        String json = """
            [{"id": "M1", "type": "MULTIPLE_CHOICE", "prompt": "Pick", "expected_answer": "B",
              "choices": ["one", "two"]}]""";
        QuestionRow row = new JsonDatasetParser().parse(json).getFirst();
        assertEquals("one|two", row.choices());
        assertEquals("B", row.expectedAnswer());
    }

    @Test
    void jsonLinesReportsBadLines() {
        String jsonl = "{\"id\":\"A\",\"type\":\"SHORT_ANSWER\",\"prompt\":\"p\",\"expected_answer\":\"x\"}\n{not json}\n";
        InvalidDatasetException e = assertThrows(InvalidDatasetException.class, () -> new JsonDatasetParser().parse(jsonl));
        assertTrue(e.getProblems().getFirst().startsWith("Line 2"));
    }

    @Test
    void factoryPicksParserByExtension() {
        assertInstanceOf(CsvDatasetParser.class, DatasetParserFactory.forFileName("a.CSV"));
        assertInstanceOf(JsonDatasetParser.class, DatasetParserFactory.forFileName("a.jsonl"));
        assertThrows(InvalidDatasetException.class, () -> DatasetParserFactory.forFileName("a.xlsx"));
    }
}
