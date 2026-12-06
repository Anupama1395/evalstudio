package com.example.demo.export;

import com.example.demo.analytics.AnalyticsService;
import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.RunService;
import com.example.demo.shared.NotFoundException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExportService {

    public record ExportedFile(String fileName, String contentType, byte[] content) {}

    private final Map<String, ReportExporter> exporters;
    private final RunService runs;

    public ExportService(List<ReportExporter> exporters, RunService runs) {
        this.exporters = exporters.stream().collect(Collectors.toMap(ReportExporter::format, Function.identity()));
        this.runs = runs;
    }

    @Transactional(readOnly = true)
    public ExportedFile export(Long runId, String format) {
        ReportExporter exporter = exporters.get(format);
        if (exporter == null) throw new NotFoundException("Export format", format);

        EvaluationRun run = runs.get(runId);
        List<ModelResponse> responses = runs.responses(runId);
        RunReport report = RunReport.builder()
            .run(run)
            .datasetName(run.getDataset().getName())
            .summary(AnalyticsService.summarize(responses))
            .responses(responses)
            .build();

        String body = exporter.export(report);
        return new ExportedFile("evalstudio-run-" + runId + "." + exporter.fileExtension(),
            exporter.contentType(), body.getBytes(StandardCharsets.UTF_8));
    }
}
