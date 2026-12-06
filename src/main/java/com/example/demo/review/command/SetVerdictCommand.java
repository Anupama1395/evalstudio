package com.example.demo.review.command;

import com.example.demo.evaluation.Verdict;
import com.example.demo.review.ReviewLedger;

/** Base command: set a response's final verdict, remembering enough to undo it. */
public class SetVerdictCommand implements ReviewCommand {

    private final ReviewLedger ledger;
    private final Long responseId;
    private final Verdict verdict;
    private final String note;
    private ReviewLedger.Applied applied;

    /** Factory method: the invoker asks for "a command for this verdict" without naming classes. */
    public static SetVerdictCommand forVerdict(ReviewLedger ledger, Long responseId, Verdict verdict, String note) {
        return switch (verdict) {
            case PASS -> new MarkPassCommand(ledger, responseId, note);
            case FAIL -> new MarkFailCommand(ledger, responseId, note);
            case NEEDS_REVIEW -> new ReopenCommand(ledger, responseId, note);
        };
    }

    public SetVerdictCommand(ReviewLedger ledger, Long responseId, Verdict verdict, String note) {
        this.ledger = ledger;
        this.responseId = responseId;
        this.verdict = verdict;
        this.note = note;
    }

    @Override
    public void execute() {
        applied = ledger.apply(responseId, verdict, note);
    }

    @Override
    public void undo() {
        if (applied == null) throw new IllegalStateException("Command was never executed");
        ledger.revert(responseId, applied);
        applied = null;
    }

    @Override
    public String description() {
        return "Marked response #" + responseId + " as " + verdict.getLabel();
    }

    public Long responseId() {
        return responseId;
    }

    public Verdict verdict() {
        return verdict;
    }
}
