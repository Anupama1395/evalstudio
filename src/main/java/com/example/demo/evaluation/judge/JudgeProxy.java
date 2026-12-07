package com.example.demo.evaluation.judge;

import com.example.demo.dataset.Question;
import java.util.function.Supplier;

/**
 * Design pattern: Proxy (virtual + protection proxy).
 *
 * Stands in for the real judge and controls access to it:
 * <ul>
 *   <li><b>virtual</b>: the real judge (and its model client) is only created on the first
 *       open-ended answer, so runs without such questions never touch the judge model;</li>
 *   <li><b>protection</b>: at most {@code maxCalls} judge calls per run, so a large dataset
 *       cannot run up unbounded cost or time; and a judge failure becomes an "unreliable"
 *       verdict for human review instead of failing the whole run.</li>
 * </ul>
 * Unlike a decorator it adds no new behaviour to the judgement itself; it decides whether and
 * when the real judge is called. Callers cannot tell the proxy from the real judge.
 */
public class JudgeProxy implements Judge {

    private final Supplier<Judge> factory;
    private final String description;
    private final int maxCalls;
    private Judge real;
    private int calls;

    public JudgeProxy(Supplier<Judge> factory, String description, int maxCalls) {
        if (maxCalls < 1) throw new IllegalArgumentException("maxCalls must be at least 1");
        this.factory = factory;
        this.description = description;
        this.maxCalls = maxCalls;
    }

    @Override
    public synchronized JudgeVerdict evaluate(Question question, String answer) {
        if (calls >= maxCalls) {
            return JudgeVerdict.unreliable("Judge budget of " + maxCalls + " calls for this run is used up; please review.");
        }
        calls++;
        try {
            if (real == null) real = factory.get();
            return real.evaluate(question, answer);
        } catch (RuntimeException e) {
            return JudgeVerdict.unreliable("The judge model failed: "
                + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        }
    }

    @Override
    public String describe() {
        return description;
    }

    /** True once the real judge has been created (for tests and diagnostics). */
    public synchronized boolean isInitialized() {
        return real != null;
    }

    public synchronized int callsMade() {
        return calls;
    }
}
