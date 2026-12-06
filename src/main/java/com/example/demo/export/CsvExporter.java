package com.example.demo.export;

import com.example.demo.evaluation.ModelResponse;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class CsvExporter extends ReportExporter {

    private static final String[] COLUMNS = {"run_id", "model", "question_id", "category", "type", "prompt",
        "expected_answer", "model_response", "extracted_answer", "exact_match", "similarity", "overall_score",
        "latency_ms", "auto_verdict", "final_verdict", "review_note", "error"};

    @Override
    protected void writeHeader(RunReport report, StringBuilder out) {
        out.append(String.join(",", COLUMNS)).append("\r\n");
    }

    @Override
    protected void writeResponse(RunReport report, ModelResponse r, StringBuilder out) {
        var q = r.getQuestion();
        String[] values = {
            String.valueOf(report.run().getId()), r.getModelName(), q.getExternalId(), q.getCategory(),
            q.getType().name(), q.getPrompt(), q.getReferenceSummary(), r.getResponseText(), r.getExtractedAnswer(),
            num(r.getExactMatch()), num(r.getSimilarity()), num(r.getOverallScore()),
            String.valueOf(r.getLatencyMs()), r.getAutoVerdict().name(), r.getFinalVerdict().name(),
            r.getReviewNote(), r.getErrorMessage()};
        for (int i = 0; i < values.length; i++) {
            if (i > 0) out.append(',');
            out.append(escape(values[i]));
        }
        out.append("\r\n");
    }

    static String escape(String value) {
        if (value == null) return "";
        boolean quote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String v = value.replace("\"", "\"\"");
        return quote ? "\"" + v + "\"" : v;
    }

    private static String num(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    @Override public String format() { return "csv"; }
    @Override public String contentType() { return "text/csv"; }
    @Override public String fileExtension() { return "csv"; }
}
