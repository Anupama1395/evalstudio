package com.example.demo.evaluation.judge;

import com.example.demo.shared.EvalStudioException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Registry of prototype rubrics. {@link #get} always hands out a copy (Prototype pattern). */
@Component
public class RubricCatalog {

    public static final String DEFAULT = "correctness";

    private final Map<String, JudgeRubric> prototypes = new LinkedHashMap<>();

    public RubricCatalog() {
        register(new JudgeRubric(DEFAULT, "Correctness",
            "Is the answer factually right compared with the reference?",
            List.of("The answer states the same key facts as the reference answer.",
                    "It contains no statements that contradict the reference.",
                    "Wording may differ; judge meaning, not phrasing.")));
        register(new JudgeRubric("completeness", "Completeness",
            "Does the answer cover every point in the reference?",
            List.of("Every key point of the reference answer is present.",
                    "Missing points lower the score more than extra correct detail.",
                    "Factual errors still lower the score.")));
        register(new JudgeRubric("clarity", "Clarity for a beginner",
            "Is the answer correct and easy for a beginner to follow?",
            List.of("The answer is correct compared with the reference.",
                    "It is clear and well organised; jargon is explained.",
                    "It is concise: no padding or repetition.")));
    }

    private void register(JudgeRubric rubric) {
        prototypes.put(rubric.key(), rubric);
    }

    public JudgeRubric get(String key) {
        JudgeRubric prototype = prototypes.get(key == null || key.isBlank() ? DEFAULT : key);
        if (prototype == null) throw new EvalStudioException("Unknown judge rubric '" + key + "'");
        return prototype.copy();
    }

    public boolean exists(String key) {
        return key == null || key.isBlank() || prototypes.containsKey(key);
    }

    /** Copies of every prototype, for the run form. */
    public List<JudgeRubric> all() {
        return prototypes.values().stream().map(JudgeRubric::copy).toList();
    }
}
