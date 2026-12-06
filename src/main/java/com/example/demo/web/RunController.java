package com.example.demo.web;

import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.Verdict;
import com.example.demo.export.ExportService;
import com.example.demo.shared.EvalStudioException;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RunController {

    private final EvalStudioFacade studio;

    public RunController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping("/runs")
    public String list(Model model) {
        model.addAttribute("active", "runs");
        model.addAttribute("runs", studio.allRuns());
        return "runs";
    }

    @GetMapping("/runs/new")
    public String newRun(@RequestParam(value = "datasetId", required = false) Long datasetId, Model model) {
        model.addAttribute("active", "new-run");
        model.addAttribute("datasets", studio.datasetOverviews());
        model.addAttribute("providers", studio.providers());
        model.addAttribute("selectedDataset", datasetId);
        return "run-new";
    }

    @PostMapping("/runs")
    public String start(@RequestParam(value = "datasetId", required = false) Long datasetId,
                        @RequestParam(value = "models", required = false) List<String> models,
                        @RequestParam(value = "sampleSize", required = false) Integer sampleSize,
                        @RequestParam(value = "useCache", defaultValue = "false") boolean useCache,
                        @RequestParam(value = "name", required = false) String name,
                        Model model) {
        try {
            EvaluationRun run = studio.startRun(datasetId, models, sampleSize, useCache, name);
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
                         Model model) {
        EvaluationRun run = studio.run(id);
        List<ModelResponse> all = studio.responses(id);
        List<ModelResponse> shown = all.stream()
            .filter(r -> modelFilter == null || modelFilter.isBlank() || r.getModelName().equals(modelFilter))
            .filter(r -> verdictFilter == null || r.getFinalVerdict() == verdictFilter)
            .filter(r -> categoryFilter == null || categoryFilter.isBlank()
                || r.getQuestion().getCategory().equals(categoryFilter))
            .toList();

        model.addAttribute("active", "runs");
        model.addAttribute("run", run);
        model.addAttribute("datasetName", run.getDataset().getName());
        model.addAttribute("summary", studio.summary(id));
        model.addAttribute("responses", shown);
        model.addAttribute("totalResponses", all.size());
        model.addAttribute("verdicts", Verdict.values());
        model.addAttribute("modelFilter", modelFilter);
        model.addAttribute("verdictFilter", verdictFilter);
        model.addAttribute("categoryFilter", categoryFilter);
        return "run";
    }

    @PostMapping("/runs/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        studio.cancelRun(id);
        redirect.addFlashAttribute("message", "Cancel requested. The run stops after the current question.");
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
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(file.fileName()).build().toString())
            .contentType(MediaType.parseMediaType(file.contentType() + ";charset=UTF-8"))
            .body(file.content());
    }
}
