package com.example.demo.evaluation;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Design pattern: State.
 *
 * The lifecycle of an evaluation run. Each state object decides for itself which states may
 * follow it and what "cancel" means while the run is in it, instead of if/else chains on the
 * status spread over the services:
 * <pre>
 *   QUEUED ──► RUNNING ──► COMPLETED
 *     │           ├──────► FAILED
 *     │           └──────► CANCELLED   (stops after the current question)
 *     ├──────────────────► CANCELLED   (cancelled at once, never started)
 *     └──────────────────► FAILED      (interrupted by a restart)
 * </pre>
 * The finished states accept no further transition. The database updates are guarded with
 * {@link #statesThatCanMoveTo}, so a stale or concurrent update can never break these rules.
 */
public enum RunStatus {

    QUEUED {
        @Override
        public Set<RunStatus> nextStates() {
            return EnumSet.of(RUNNING, CANCELLED, FAILED);
        }

        @Override
        public CancelAction onCancel() {
            return CancelAction.CANCEL_NOW;
        }
    },

    RUNNING {
        @Override
        public Set<RunStatus> nextStates() {
            return EnumSet.of(COMPLETED, CANCELLED, FAILED);
        }

        @Override
        public CancelAction onCancel() {
            return CancelAction.STOP_AFTER_CURRENT_QUESTION;
        }
    },

    COMPLETED,
    FAILED,
    CANCELLED;

    /** What a cancel request does in a given state. */
    public enum CancelAction {
        /** Not started yet: cancel immediately. */
        CANCEL_NOW,
        /** In progress: let the current model call finish, then stop. */
        STOP_AFTER_CURRENT_QUESTION,
        /** Already finished: nothing to do. */
        NOTHING_TO_CANCEL
    }

    /** States this one may move to. Finished states return an empty set. */
    public Set<RunStatus> nextStates() {
        return EnumSet.noneOf(RunStatus.class);
    }

    public CancelAction onCancel() {
        return CancelAction.NOTHING_TO_CANCEL;
    }

    /** Name for people, e.g. "Completed". */
    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    public boolean canMoveTo(RunStatus next) {
        return nextStates().contains(next);
    }

    public boolean isFinished() {
        return nextStates().isEmpty();
    }

    /** Every state from which {@code target} may be reached; used in guarded UPDATE statements. */
    public static List<RunStatus> statesThatCanMoveTo(RunStatus target) {
        return Arrays.stream(values()).filter(s -> s.canMoveTo(target)).toList();
    }
}
