package com.example.demo.review;

import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.ModelResponseRepository;
import com.example.demo.evaluation.Verdict;
import com.example.demo.review.command.*;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public entry point of the review module; acts as the Command invoker. */
@Service
public class ReviewService {

    private final ReviewLedger ledger;
    private final CommandHistory history;
    private final ModelResponseRepository responses;
    private final ReviewDecisionRepository decisions;
    private final ApplicationEventPublisher events;

    public ReviewService(ReviewLedger ledger, CommandHistory history, ModelResponseRepository responses,
                         ReviewDecisionRepository decisions, ApplicationEventPublisher events) {
        this.ledger = ledger;
        this.history = history;
        this.responses = responses;
        this.decisions = decisions;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ModelResponse> queue(Long runId) {
        return responses.findByVerdict(Verdict.NEEDS_REVIEW, runId);
    }

    public long pendingCount() {
        return responses.countByFinalVerdict(Verdict.NEEDS_REVIEW);
    }

    public String decide(Long responseId, Verdict verdict, String note) {
        ReviewCommand command = switch (verdict) {
            case PASS -> new MarkPassCommand(ledger, responseId, note);
            case FAIL -> new MarkFailCommand(ledger, responseId, note);
            case NEEDS_REVIEW -> new ReopenCommand(ledger, responseId, note);
        };
        command.execute();
        history.push(command);
        events.publishEvent(new ReviewDecidedEvent(responseId, command.description(), false));
        return command.description();
    }

    public Optional<String> undoLast() {
        Optional<ReviewCommand> last = history.pop();
        last.ifPresent(command -> {
            command.undo();
            Long id = command instanceof SetVerdictCommand set ? set.responseId() : null;
            events.publishEvent(new ReviewDecidedEvent(id, "Undid: " + command.description(), true));
        });
        return last.map(c -> "Undid: " + c.description());
    }

    public Optional<String> lastAction() {
        return history.peekDescription();
    }

    @Transactional(readOnly = true)
    public List<ReviewDecision> decisions(Long responseId) {
        return decisions.findByResponseIdOrderByDecidedAtDescIdDesc(responseId);
    }

    public long decisionCount() {
        return decisions.countByUndoneFalse();
    }
}
