package com.example.demo.web;

import com.example.demo.analytics.RunSummary;
import com.example.demo.dataset.DatasetRepository;
import com.example.demo.evaluation.EvaluationRequest;
import com.example.demo.evaluation.EvaluationResult;
import com.example.demo.evaluation.EvaluationService;
import com.example.demo.shared.EvalStudioException;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class EvaluationController {

    private final EvaluationService service;
    private final DatasetRepository repository;

    public EvaluationController(EvaluationService service, DatasetRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("dataset", repository.findAll());
        return "index";
    }

    @PostMapping("/evaluate")
    public String evaluate(@RequestParam("provider") String provider, Model model) {
        model.addAttribute("dataset", repository.findAll());
        try {
            EvaluationRequest request = new EvaluationRequest.Builder()
                .provider(provider)
                .cases(repository.findAll())
                .build();

            List<EvaluationResult> results = service.execute(request);
            model.addAttribute("results", results);
            model.addAttribute("summary", RunSummary.from(results));
            model.addAttribute("provider", provider);
        } catch (EvalStudioException e) {
            model.addAttribute("error", "Evaluation failed: " + e.getMessage());
        }
        return "index";
    }
}
