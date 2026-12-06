package com.example.demo.review.command;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The invoker's memory: executed commands, newest first, so the last one can be undone. */
@Component
public class CommandHistory {

    private static final int MAX = 100;

    private final Deque<ReviewCommand> done = new ArrayDeque<>();

    public synchronized void push(ReviewCommand command) {
        done.push(command);
        if (done.size() > MAX) done.removeLast();
    }

    public synchronized Optional<ReviewCommand> pop() {
        return Optional.ofNullable(done.poll());
    }

    public synchronized Optional<String> peekDescription() {
        return Optional.ofNullable(done.peek()).map(ReviewCommand::description);
    }

    public synchronized int size() {
        return done.size();
    }
}
