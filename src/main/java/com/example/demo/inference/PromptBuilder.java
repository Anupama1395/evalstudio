package com.example.demo.inference;

import com.example.demo.dataset.Question;
import java.util.List;
import org.springframework.stereotype.Component;

/** Builds the exact text sent to a model, with instructions that depend on the question type. */
@Component
public class PromptBuilder {

    public String build(Question question) {
        return switch (question.getType()) {
            case SHORT_ANSWER -> """
                Answer the question concisely. Reply with only the answer, no explanation.

                Question: %s""".formatted(question.getPrompt());
            case MULTIPLE_CHOICE -> """
                Choose the correct option. Reply with only the letter of the correct option.

                Question: %s
                %s""".formatted(question.getPrompt(), options(question.getChoiceList()));
            case CODE_PYTHON -> """
                Write a Python solution for the task below. Reply with only the code in a single
                ```python code block. Do not include tests, examples or explanations.

                Task: %s""".formatted(question.getPrompt());
            case OPEN_ENDED -> """
                Answer the question in two to four clear sentences.

                Question: %s""".formatted(question.getPrompt());
        };
    }

    private static String options(List<String> choices) {
        StringBuilder sb = new StringBuilder("Options:");
        for (int i = 0; i < choices.size(); i++) {
            sb.append('\n').append(Question.letterFor(i)).append(") ").append(choices.get(i));
        }
        return sb.toString();
    }
}
