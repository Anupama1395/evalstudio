package com.example.demo.evaluation.scoring;

import com.example.demo.dataset.Question;
import com.example.demo.dataset.QuestionType;
import com.example.demo.evaluation.ScoreResult;
import com.example.demo.evaluation.code.ExecutionResult;
import com.example.demo.evaluation.code.PythonRunner;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Functional correctness: the model's code is executed together with the dataset's assert
 * statements. Different implementations that behave the same all pass.
 */
@Component
public class CodeExecutionScorer implements QuestionScorer {

    private final PythonRunner runner;

    public CodeExecutionScorer(PythonRunner runner) {
        this.runner = runner;
    }

    @Override
    public QuestionType supports() {
        return QuestionType.CODE_PYTHON;
    }

    @Override
    public ScoreResult score(Question question, String answer) {
        Optional<String> code = CodeExtractor.extract(answer);
        if (code.isEmpty()) {
            return new ScoreResult(0, 0, 0, null, "No Python code found in the answer", false);
        }

        String program = code.get() + "\n\n# --- EvalStudio tests ---\n" + question.getTestCode()
            + "\nprint('ALL TESTS PASSED')\n";
        ExecutionResult result = runner.run(program);

        return switch (result.status()) {
            case PASSED -> new ScoreResult(1, 1, 1, code.get(), output(result), false);
            case FAILED -> new ScoreResult(0, 0, 0, code.get(), output(result), false);
            case TIMEOUT, ERROR -> new ScoreResult(0, 0, 0, code.get(), output(result), true);
        };
    }

    private static String output(ExecutionResult r) {
        return "[" + r.status() + ", exit " + r.exitCode() + ", " + r.durationMs() + " ms]\n" + r.output();
    }
}
