package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.DatasetRepository;
import com.example.demo.service.EvaluationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Controller
public class EvaluationController {

    private final EvaluationService service;
    private final DatasetRepository repository;

    public EvaluationController(
            EvaluationService service,
            DatasetRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("dataset", repository.findAll());
        return "index";
    }

    @PostMapping("/evaluate")
    public String evaluate(
            @RequestParam("provider") String provider,
            Model model) {

        model.addAttribute("dataset", repository.findAll());

        try {
            EvaluationRequest request =
                new EvaluationRequest.Builder()
                    .provider(provider)
                    .cases(repository.findAll())
                    .build();

            List<EvaluationResult> results =
                service.execute(request);

            double accuracy = results.stream()
                .mapToDouble(EvaluationResult::exactMatch)
                .average().orElse(0) * 100;

            double overall = results.stream()
                .mapToDouble(EvaluationResult::overallScore)
                .average().orElse(0) * 100;

            double latency = results.stream()
                .mapToLong(EvaluationResult::latencyMs)
                .average().orElse(0);

            long failures = results.stream()
                .filter(r -> r.exactMatch() == 0)
                .count();

            model.addAttribute("results", results);
            model.addAttribute("accuracy", accuracy);
            model.addAttribute("overall", overall);
            model.addAttribute("latency", latency);
            model.addAttribute("failures", failures);
            model.addAttribute("provider", provider);

        } catch (RuntimeException e) {
            model.addAttribute("error",
                "Evaluation failed. Check the provider and model setup.");
        }

        return "index";
    }
}
