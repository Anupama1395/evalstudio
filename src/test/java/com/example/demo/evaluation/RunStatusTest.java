package com.example.demo.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** State pattern: each run state owns its allowed transitions and its meaning of "cancel". */
class RunStatusTest {

    @Test
    void queuedRunsCanStartBeCancelledOrFail() {
        assertTrue(RunStatus.QUEUED.canMoveTo(RunStatus.RUNNING));
        assertTrue(RunStatus.QUEUED.canMoveTo(RunStatus.CANCELLED));
        assertTrue(RunStatus.QUEUED.canMoveTo(RunStatus.FAILED));
        assertFalse(RunStatus.QUEUED.canMoveTo(RunStatus.COMPLETED), "a run cannot complete without running");
        assertEquals(RunStatus.CancelAction.CANCEL_NOW, RunStatus.QUEUED.onCancel());
    }

    @Test
    void runningRunsStopAfterTheCurrentQuestion() {
        assertTrue(RunStatus.RUNNING.canMoveTo(RunStatus.COMPLETED));
        assertFalse(RunStatus.RUNNING.canMoveTo(RunStatus.QUEUED), "no going back");
        assertEquals(RunStatus.CancelAction.STOP_AFTER_CURRENT_QUESTION, RunStatus.RUNNING.onCancel());
    }

    @Test
    void finishedStatesAreFinal() {
        for (RunStatus done : List.of(RunStatus.COMPLETED, RunStatus.FAILED, RunStatus.CANCELLED)) {
            assertTrue(done.isFinished());
            assertTrue(done.nextStates().isEmpty());
            assertEquals(RunStatus.CancelAction.NOTHING_TO_CANCEL, done.onCancel());
        }
        assertFalse(RunStatus.QUEUED.isFinished());
        assertFalse(RunStatus.RUNNING.isFinished());
    }

    @Test
    void guardedUpdatesUseTheStatesThatMayReachATarget() {
        assertEquals(List.of(RunStatus.QUEUED), RunStatus.statesThatCanMoveTo(RunStatus.RUNNING));
        assertEquals(List.of(RunStatus.RUNNING), RunStatus.statesThatCanMoveTo(RunStatus.COMPLETED));
        assertEquals(List.of(RunStatus.QUEUED, RunStatus.RUNNING), RunStatus.statesThatCanMoveTo(RunStatus.CANCELLED));
    }
}
