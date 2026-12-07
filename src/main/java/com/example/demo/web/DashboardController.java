package com.example.demo.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final EvalStudioFacade studio;

    public DashboardController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("active", "dashboard");
        model.addAttribute("stats", studio.stats());
        model.addAttribute("leaderboard", studio.leaderboard());
        model.addAttribute("runs", studio.recentRuns());
        model.addAttribute("activity", studio.recentActivity());
        model.addAttribute("providers", studio.providers());
        return "index";
    }

    @GetMapping("/models")
    public String models(Model model) {
        model.addAttribute("active", "models");
        model.addAttribute("providers", studio.providers());
        model.addAttribute("leaderboard", studio.leaderboard());
        return "models";
    }
}
