package com.example.demo.review.command;

import com.example.demo.evaluation.Verdict;
import com.example.demo.review.ReviewLedger;

public class MarkPassCommand extends SetVerdictCommand {
    public MarkPassCommand(ReviewLedger ledger, Long responseId, String note) {
        super(ledger, responseId, Verdict.PASS, note);
    }
}
