package com.example.demo.web;

import com.example.demo.analytics.LeaderboardEntry;
import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.inference.ProviderInfo;
import com.example.demo.shared.EvalStudioException;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The two exploration pages: the Model Arena (head to head) and the Playground (one prompt, many models). */
@Controller
public class PlaygroundController {

    /** Prompts the mock model knows, so the Playground shows real answers even without Ollama. */
    static final List<String[]> EXAMPLES = List.of(
        new String[] {"Which data structure works in LIFO order?", "Stack"},
        new String[] {"Which design pattern ensures a class has only one instance?", "Singleton"},
        new String[] {"Which design pattern converts the interface of a class into another one clients expect?", "Adapter"},
        new String[] {"Which HTTP method typically retrieves a resource?", "GET"},
        new String[] {"Explain the Observer design pattern and when to use it.", ""});

    private final EvalStudioFacade studio;

    public PlaygroundController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping("/arena")
    public String arena(@RequestParam(required = false) String a, @RequestParam(required = false) String b,
                        @RequestParam(required = false) Long runId, Model model) {
        model.addAttribute("active", "arena");
        List<String> models = studio.leaderboard().stream().map(LeaderboardEntry::model).toList();
        model.addAttribute("models", models);
        if (models.size() < 2) {
            return "arena";
        }
        String modelA = models.contains(a) ? a : models.get(0);
        String modelB = models.contains(b) ? b : models.stream().filter(m -> !m.equals(modelA)).findFirst().orElseThrow();
        model.addAttribute("a", modelA);
        model.addAttribute("b", modelB);

        List<EvaluationRun> runs = studio.completedRuns().stream()
            .filter(r -> r.getModelNames().contains(modelA) && r.getModelNames().contains(modelB))
            .toList();
        Long scope = runId != null && runs.stream().anyMatch(r -> r.getId().equals(runId)) ? runId : null;
        model.addAttribute("runs", runs);
        model.addAttribute("runId", scope);

        if (modelA.equals(modelB)) {
            model.addAttribute("error", "Pick two different models.");
            return "arena";
        }
        model.addAttribute("duel", studio.headToHead(modelA, modelB, scope));
        return "arena";
    }

    @GetMapping("/playground")
    public String playground(Model model) {
        return form(model, "", "", List.of("mock"), true);
    }

    @PostMapping("/playground")
    public String ask(@RequestParam(defaultValue = "") String prompt,
                      @RequestParam(value = "expected", defaultValue = "") String expected,
                      @RequestParam(value = "models", required = false) List<String> models,
                      @RequestParam(value = "parallel", defaultValue = "false") boolean parallel, Model model) {
        List<String> chosen = models == null ? List.of() : models;
        form(model, prompt, expected, chosen, parallel);
        try {
            model.addAttribute("result", studio.askPlayground(prompt, expected, chosen, parallel));
        } catch (EvalStudioException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "playground";
    }

    private String form(Model model, String prompt, String expected, List<String> chosen, boolean parallel) {
        List<ProviderInfo> providers = studio.providers();
        model.addAttribute("active", "playground");
        model.addAttribute("providers", providers);
        model.addAttribute("prompt", prompt);
        model.addAttribute("expected", expected);
        model.addAttribute("chosen", chosen);
        model.addAttribute("examples", EXAMPLES);
        model.addAttribute("parallel", parallel);
        model.addAttribute("maxParallel", studio.maxParallelModels());
        return "playground";
    }
}
