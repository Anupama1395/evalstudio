package com.example.demo.evaluation;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Thread-safe set of runs the user asked to cancel; checked between questions. */
@Component
public class CancellationRegistry {

    private final Set<Long> requested = ConcurrentHashMap.newKeySet();

    public void request(Long runId) {
        requested.add(runId);
    }

    public boolean isRequested(Long runId) {
        return requested.contains(runId);
    }

    public void clear(Long runId) {
        requested.remove(runId);
    }
}
