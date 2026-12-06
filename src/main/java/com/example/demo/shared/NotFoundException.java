package com.example.demo.shared;

public class NotFoundException extends EvalStudioException {
    public NotFoundException(String what, Object id) {
        super(what + " " + id + " was not found");
    }
}
