package com.example.demo.dataset.validation;

/** Builds the standard validation chain used for every upload. */
public final class ValidationChain {

    private ValidationChain() {
    }

    public static RowValidator standard() {
        RowValidator head = new SizeLimitValidator();
        head.linkWith(new RequiredFieldsValidator())
            .linkWith(new DuplicateIdValidator())
            .linkWith(new QuestionTypeValidator());
        return head;
    }
}
