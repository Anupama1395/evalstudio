package com.example.demo.web;

import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.RunStatus;
import java.util.List;
import java.util.Locale;

/**
 * The search and filters on the Runs page: text in the run name, dataset name or a model name,
 * a status, and a dataset. Empty values mean "any".
 */
public record RunListFilter(String query, RunStatus status, Long datasetId) {

    public RunListFilter {
        query = query == null || query.isBlank() ? null : query.strip();
    }

    public boolean isActive() {
        return query != null || status != null || datasetId != null;
    }

    public List<EvaluationRun> apply(List<EvaluationRun> runs) {
        return runs.stream().filter(this::matches).toList();
    }

    private boolean matches(EvaluationRun run) {
        if (status != null && run.getStatus() != status) return false;
        if (datasetId != null && !datasetId.equals(run.getDataset().getId())) return false;
        if (query == null) return true;
        String q = query.toLowerCase(Locale.ROOT);
        return contains(run.getName(), q) || contains(run.getDataset().getName(), q)
            || run.getModelNames().stream().anyMatch(m -> contains(m, q));
    }

    private static boolean contains(String text, String lowerQuery) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }
}
