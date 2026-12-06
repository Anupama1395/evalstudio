package com.example.demo.review;

import com.example.demo.evaluation.Verdict;
import com.example.demo.review.command.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReviewCommandTest {

    private final ReviewLedger ledger = mock(ReviewLedger.class);

    @Test
    void executeAppliesAndUndoReverts() {
        ReviewLedger.Applied applied = new ReviewLedger.Applied(10L, Verdict.NEEDS_REVIEW, null);
        when(ledger.apply(1L, Verdict.PASS, "looks right")).thenReturn(applied);

        ReviewCommand command = new MarkPassCommand(ledger, 1L, "looks right");
        command.execute();
        command.undo();

        verify(ledger).apply(1L, Verdict.PASS, "looks right");
        verify(ledger).revert(1L, applied);
        assertEquals("Marked response #1 as PASS", command.description());
    }

    @Test
    void undoBeforeExecuteIsAnError() {
        assertThrows(IllegalStateException.class, () -> new MarkFailCommand(ledger, 1L, null).undo());
    }

    @Test
    void historyIsLastInFirstOut() {
        CommandHistory history = new CommandHistory();
        history.push(new MarkPassCommand(ledger, 1L, null));
        history.push(new ReopenCommand(ledger, 2L, null));
        assertEquals("Marked response #2 as NEEDS REVIEW", history.pop().orElseThrow().description());
        assertEquals(1, history.size());
    }
}
