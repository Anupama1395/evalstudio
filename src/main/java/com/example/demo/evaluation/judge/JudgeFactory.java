package com.example.demo.evaluation.judge;

import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.Text;
import org.springframework.stereotype.Component;

/** Gives each run its judge: the Null Object when none was chosen, otherwise a proxied LLM judge. */
@Component
public class JudgeFactory {

    private final ProviderRegistry providers;
    private final RubricCatalog rubrics;
    private final int maxCallsPerRun;

    public JudgeFactory(ProviderRegistry providers, RubricCatalog rubrics, EvalStudioProperties properties) {
        this.providers = providers;
        this.rubrics = rubrics;
        this.maxCallsPerRun = properties.judge().maxCallsPerRun();
    }

    public Judge forRun(EvaluationRun run) {
        if (Text.isBlank(run.getJudgeModel())) return NoJudge.INSTANCE;
        JudgeRubric rubric = rubrics.get(run.getJudgeRubric()).withInstruction(run.getJudgeInstructions());
        String model = run.getJudgeModel();
        return new JudgeProxy(() -> new LlmJudge(providers.create(model, run.isUseCache()), rubric),
            model + " (" + rubric.label() + ")", maxCallsPerRun);
    }
}
