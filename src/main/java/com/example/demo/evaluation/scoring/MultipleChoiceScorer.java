package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Extracts the chosen letter; no letter found means a human should look at it. */
@Component
public class MultipleChoiceScorer implements QuestionScorer {

    @Override
    public QuestionType supports() {
        return QuestionType.MULTIPLE_CHOICE;
    }

    @Override
    public ScoreResult score(Question question, String answer) {
        Optional<String> letter = LetterExtractor.extract(answer, question.getChoiceList());
        if (letter.isEmpty()) {
            return new ScoreResult(0, 0, 0, null, "No option letter found in the answer", true);
        }
        double correct = letter.get().equalsIgnoreCase(question.getExpectedAnswer()) ? 1.0 : 0.0;
        return new ScoreResult(correct, correct, correct, letter.get(), null, false);
    }
}
