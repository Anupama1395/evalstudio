package com.example.demo.review;

/** Published after a review decision or an undo (Observer pattern). */
public record ReviewDecidedEvent(Long responseId, String description, boolean undo) {}
