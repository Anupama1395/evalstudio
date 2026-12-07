package com.example.demo.web;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Adds what the sidebar shows on every page (the number of answers waiting for review).
 * Limited to the page controllers, so the JSON API polled by the progress bar stays cheap.
 */
@ControllerAdvice(assignableTypes = {DashboardController.class, DatasetController.class,
    RunController.class, ReviewController.class, PlaygroundController.class})
public class NavigationModel {

    private final EvalStudioFacade studio;

    public NavigationModel(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @ModelAttribute
    public void navigation(Model model) {
        model.addAttribute("navReviewCount", studio.pendingReviewCount());
    }
}
