package com.example.demo.web;

import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.RunStatus;
import com.example.demo.evaluation.Verdict;
import com.example.demo.export.ExportService;
import com.example.demo.shared.EvalStudioException;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Controller
public class RunController {

    private final EvalStudioFacade studio;

    public RunController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping("/runs")
    public String list(@RequestParam(value = "q", required = false) String query,
                       @RequestParam(value = "status", required = false) RunStatus status,
                       @RequestParam(value = "datasetId", required = false) Long datasetId,
                       @RequestParam(value = "page", required = false) Integer page,
                       Model model) {
        List<EvaluationRun> all = studio.allRuns();
        RunListFilter filter = new RunListFilter(query, status, datasetId);
        model.addAttribute("active", "runs");
        model.addAttribute("filter", filter);
        model.addAttribute("totalRuns", all.size());
        model.addAttribute("statuses", RunStatus.values());
        model.addAttribute("datasets", studio.datasetOverviews());
        model.addAttribute("page", Page.of(filter.apply(all), page, Page.DEFAULT_SIZE,
            ServletUriComponentsBuilder.fromCurrentRequest()));
        return "runs";
    }

    @GetMapping("/runs/new")
    public String newRun(@RequestParam(value = "datasetId", required = false) Long datasetId, Model model) {
        model.addAttribute("active", "new-run");
        model.addAttribute("datasets", studio.datasetOverviews());
        model.addAttribute("providers", studio.providers());
        model.addAttribute("rubrics", studio.rubrics());
        model.addAttribute("maxParallel", studio.maxParallelModels());
        model.addAttribute("selectedDataset", datasetId);
        return "run-new";
    }

    @PostMapping("/runs")
    public String start(@RequestParam(value = "datasetId", required = false) Long datasetId,
                        @RequestParam(value = "models", required = false) List<String> models,
                        @RequestParam(value = "sampleSize", required = false) Integer sampleSize,
                        @RequestParam(value = "useCache", defaultValue = "false") boolean useCache,
                        @RequestParam(value = "parallelModels", defaultValue = "false") boolean parallelModels,
                        @RequestParam(value = "name", required = false) String name,
                        @RequestParam(value = "judgeModel", required = false) String judgeModel,
                        @RequestParam(value = "judgeRubric", required = false) String judgeRubric,
                        @RequestParam(value = "judgeInstructions", required = false) String judgeInstructions,
                        Model model) {
        try {
            EvaluationRun run = studio.startRun(datasetId, models, sampleSize, useCache, parallelModels, name,
                judgeModel, judgeRubric, judgeInstructions);
            return "redirect:/runs/" + run.getId();
        } catch (EvalStudioException | IllegalArgumentException e) {
            model.addAttribute("error", "Evaluation failed: " + e.getMessage());
            return newRun(datasetId, model);
        }
    }

    @GetMapping("/runs/{id}")
    public String detail(@PathVariable Long id,
                         @RequestParam(value = "model", required = false) String modelFilter,
                         @RequestParam(value = "verdict", required = false) Verdict verdictFilter,
                         @RequestParam(value = "category", required = false) String categoryFilter,
                         @RequestParam(value = "tab", required = false) String tab,
                         @RequestParam(value = "page", required = false) Integer page,
                         Model model) {
        EvaluationRun run = studio.run(id);
        List<ModelResponse> all = studio.responses(id);
        List<ModelResponse> shown = new ResponseFilter(modelFilter, verdictFilter, categoryFilter).apply(all);
        boolean filtering = hasText(modelFilter) || verdictFilter != null || hasText(categoryFilter);

        model.addAttribute("active", "runs");
        model.addAttribute("tab", "answers".equals(tab) || filtering || page != null ? "answers" : "overview");
        model.addAttribute("run", run);
        model.addAttribute("datasetName", run.getDataset().getName());
        model.addAttribute("summary", studio.summary(id));
        model.addAttribute("answers", Page.of(shown, page, 25, ServletUriComponentsBuilder.fromCurrentRequest()));
        model.addAttribute("filtering", filtering);
        model.addAttribute("totalResponses", all.size());
        model.addAttribute("verdicts", Verdict.values());
        model.addAttribute("modelFilter", modelFilter);
        model.addAttribute("verdictFilter", verdictFilter);
        model.addAttribute("categoryFilter", categoryFilter);
        return "run";
    }

    @PostMapping("/runs/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        String message = switch (studio.cancelRun(id)) {
            case CANCEL_NOW -> "Run cancelled before it started.";
            case STOP_AFTER_CURRENT_QUESTION -> "Cancel requested. The run stops after the current question.";
            case NOTHING_TO_CANCEL -> "This run has already finished.";
        };
        redirect.addFlashAttribute("message", message);
        return "redirect:/runs/" + id;
    }

    @GetMapping("/runs/{id}/compare")
    public String compare(@PathVariable Long id, Model model) {
        EvaluationRun run = studio.run(id);
        model.addAttribute("active", "runs");
        model.addAttribute("run", run);
        model.addAttribute("summary", studio.summary(id));
        model.addAttribute("disagreements", studio.disagreements(id));
        return "compare";
    }

    @GetMapping("/responses/{id}")
    public String response(@PathVariable Long id, Model model) {
        model.addAttribute("active", "runs");
        model.addAttribute("r", studio.response(id));
        model.addAttribute("decisions", studio.decisions(id));
        model.addAttribute("verdicts", Verdict.values());
        return "response";
    }

    @GetMapping("/runs/{id}/export.{format}")
    public ResponseEntity<byte[]> export(@PathVariable Long id, @PathVariable String format) {
        ExportService.ExportedFile file = studio.export(id, format);
        return Downloads.attachment(file.fileName(), file.contentType(), file.content());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
