package com.example.demo.review;

import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.ModelResponseRepository;
import com.example.demo.evaluation.Verdict;
import com.example.demo.shared.NotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The receiver in the Command pattern: knows how to actually change a verdict and how to
 * put it back. Commands call it; controllers never call it directly.
 */
@Component
public class ReviewLedger {

    private final ModelResponseRepository responses;
    private final ReviewDecisionRepository decisions;

    public ReviewLedger(ModelResponseRepository responses, ReviewDecisionRepository decisions) {
        this.responses = responses;
        this.decisions = decisions;
    }

    public record Applied(Long decisionId, Verdict previousVerdict, String previousNote) {}

    @Transactional
    public Applied apply(Long responseId, Verdict verdict, String note) {
        ModelResponse response = load(responseId);
        Verdict previous = response.getFinalVerdict();
        String previousNote = response.getReviewNote();
        response.applyReview(verdict, note == null || note.isBlank() ? null : note.strip());
        ReviewDecision decision = decisions.save(new ReviewDecision(response, previous, verdict, note));
        return new Applied(decision.getId(), previous, previousNote);
    }

    @Transactional
    public void revert(Long responseId, Applied applied) {
        ModelResponse response = load(responseId);
        response.applyReview(applied.previousVerdict(), applied.previousNote());
        decisions.findById(applied.decisionId()).ifPresent(ReviewDecision::markUndone);
    }

    private ModelResponse load(Long id) {
        return responses.findById(id).orElseThrow(() -> new NotFoundException("Response", id));
    }
}
