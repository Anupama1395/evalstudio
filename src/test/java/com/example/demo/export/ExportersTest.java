package com.example.demo.export;

import com.example.demo.analytics.AnalyticsService;
import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExportersTest {

    private RunReport report() {
        EvaluationRun run = new EvaluationRun(new Dataset("CS", null, "cs.csv"), "My run", List.of("mock"),
            List.of(1L, 2L), false);
        Question q1 = new Question("Q1", "net", QuestionType.SHORT_ANSWER, "Reliable, ordered?", "TCP", null, null);
        Question q2 = new Question("Q2", "net", QuestionType.SHORT_ANSWER, "Port?", "443", null, null);
        List<ModelResponse> responses = List.of(
            new ModelResponse(run, q1, "mock", "The answer is \"TCP\"", 5, null,
                new ScoreResult(0, .25, .45, "x", null, false), Verdict.NEEDS_REVIEW),
            new ModelResponse(run, q2, "mock", "443", 5, null, new ScoreResult(1, 1, 1, "443", null, false), Verdict.PASS));
        return RunReport.builder().run(run).datasetName("CS").summary(AnalyticsService.summarize(responses))
            .responses(responses).build();
    }

    @Test
    void csvHasHeaderAndEscapedRows() {
        String csv = new CsvExporter().export(report());
        String[] lines = csv.split("\r\n");
        assertTrue(lines[0].startsWith("run_id,model,question_id"));
        assertEquals(3, lines.length);
        assertTrue(lines[1].contains("\"Reliable, ordered?\""));
        assertTrue(lines[1].contains("\"The answer is \"\"TCP\"\"\""));
    }

    @Test
    void markdownListsOnlyNonPassingAnswers() {
        String md = new MarkdownExporter().export(report());
        assertTrue(md.contains("# EvalStudio report: My run"));
        assertTrue(md.contains("| mock | 50.0% | 1 | 0 | 1 |"));
        assertTrue(md.contains("### Q1 - mock - NEEDS REVIEW"));
        assertFalse(md.contains("### Q2"));
    }

    @Test
    void builderRequiresRunAndSummary() {
        assertThrows(IllegalArgumentException.class, () -> RunReport.builder().build());
    }
}
