package com.example.demo.review.command;

/**
 * Design pattern: Command.
 *
 * Each review action is an object with execute() and undo(). That lets the app keep a
 * history of actions, undo the last one, and log what was done, without the controller
 * knowing how verdicts are stored.
 */
public interface ReviewCommand {

    void execute();

    void undo();

    String description();
}
