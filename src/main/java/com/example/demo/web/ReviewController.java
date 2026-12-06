package com.example.demo.web;

import com.example.demo.evaluation.Verdict;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/review")
public class ReviewController {

    private final EvalStudioFacade studio;

    public ReviewController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping
    public String queue(@RequestParam(value = "runId", required = false) Long runId, Model model) {
        model.addAttribute("active", "review");
        model.addAttribute("queue", studio.reviewQueue(runId));
        model.addAttribute("runId", runId);
        model.addAttribute("runs", studio.completedRuns());
        model.addAttribute("lastAction", studio.lastReviewAction().orElse(null));
        return "review";
    }

    @PostMapping("/{responseId}")
    public String decide(@PathVariable Long responseId,
                         @RequestParam("verdict") Verdict verdict,
                         @RequestParam(value = "note", required = false) String note,
                         @RequestParam(value = "returnTo", required = false) String returnTo,
                         RedirectAttributes redirect) {
        redirect.addFlashAttribute("message", studio.decide(responseId, verdict, note));
        return "redirect:" + safeReturn(returnTo);
    }

    @PostMapping("/undo")
    public String undo(@RequestParam(value = "returnTo", required = false) String returnTo,
                       RedirectAttributes redirect) {
        redirect.addFlashAttribute("message", studio.undoLastReview().orElse("Nothing to undo."));
        return "redirect:" + safeReturn(returnTo);
    }

    /** Only allow local paths, never an external redirect. */
    private static String safeReturn(String returnTo) {
        return returnTo != null && returnTo.startsWith("/") && !returnTo.startsWith("//") ? returnTo : "/review";
    }
}
