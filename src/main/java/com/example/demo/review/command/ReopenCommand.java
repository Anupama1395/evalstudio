package com.example.demo.review.command;

import com.example.demo.evaluation.Verdict;
import com.example.demo.review.ReviewLedger;

public class ReopenCommand extends SetVerdictCommand {
    public ReopenCommand(ReviewLedger ledger, Long responseId, String note) {
        super(ledger, responseId, Verdict.NEEDS_REVIEW, note);
    }
}
