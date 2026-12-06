package com.example.demo.review.command;

import com.example.demo.evaluation.Verdict;
import com.example.demo.review.ReviewLedger;

public class MarkFailCommand extends SetVerdictCommand {
    public MarkFailCommand(ReviewLedger ledger, Long responseId, String note) {
        super(ledger, responseId, Verdict.FAIL, note);
    }
}
