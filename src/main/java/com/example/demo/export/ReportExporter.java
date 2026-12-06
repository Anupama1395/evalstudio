package com.example.demo.export;

import com.example.demo.evaluation.ModelResponse;

/**
 * Design pattern: Template Method.
 * export() fixes the shape of every report (header, one entry per response, footer);
 * each format decides how those parts look.
 */
public abstract class ReportExporter {

    public final String export(RunReport report) {
        StringBuilder out = new StringBuilder();
        writeHeader(report, out);
        for (ModelResponse response : report.responses()) {
            writeResponse(report, response, out);
        }
        writeFooter(report, out);
        return out.toString();
    }

    protected abstract void writeHeader(RunReport report, StringBuilder out);

    protected abstract void writeResponse(RunReport report, ModelResponse response, StringBuilder out);

    /** Hook: most formats need no footer. */
    protected void writeFooter(RunReport report, StringBuilder out) {
    }

    public abstract String format();

    public abstract String contentType();

    public abstract String fileExtension();
}
