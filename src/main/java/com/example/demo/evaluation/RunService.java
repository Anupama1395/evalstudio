package com.example.demo.evaluation;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.DatasetService;
import com.example.demo.dataset.Question;
import com.example.demo.evaluation.event.RunFinishedEvent;
import com.example.demo.evaluation.judge.RubricCatalog;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.shared.EvalStudioException;
import com.example.demo.shared.NotFoundException;
import com.example.demo.shared.Text;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public entry point of the evaluation module: start, cancel and read runs. */
@Service
public class RunService {

    private final RunRepository runs;
    private final ModelResponseRepository responses;
    private final DatasetService datasets;
    private final ProviderRegistry providers;
    private final RunExecutor executor;
    private final CancellationRegistry cancellations;
    private final ApplicationEventPublisher events;
    private final RubricCatalog rubrics;

    public RunService(RunRepository runs, ModelResponseRepository responses, DatasetService datasets,
                      ProviderRegistry providers, RunExecutor executor, CancellationRegistry cancellations,
                      ApplicationEventPublisher events, RubricCatalog rubrics) {
        this.runs = runs;
        this.responses = responses;
        this.datasets = datasets;
        this.providers = providers;
        this.executor = executor;
        this.cancellations = cancellations;
        this.events = events;
        this.rubrics = rubrics;
    }

    /** Saves the run as QUEUED (committed), then hands it to the background executor. */
    public EvaluationRun startRun(RunRequest request) {
        Dataset dataset = datasets.get(request.datasetId());

        List<String> models = new ArrayList<>();
        for (String model : request.models()) {
            String resolved = available(model);
            if (!models.contains(resolved)) models.add(resolved);
        }
        String judge = request.judgeModel() == null ? null : available(request.judgeModel());
        if (!rubrics.exists(request.judgeRubric())) {
            throw new EvalStudioException("Unknown judge rubric '" + request.judgeRubric() + "'");
        }

        List<Question> selected = sample(datasets.questions(dataset.getId()), request.sampleSize());
        if (selected.isEmpty()) throw new EvalStudioException("The dataset has no questions");

        String name = Text.isBlank(request.name())
            ? dataset.getName() + " - " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM d HH:mm"))
            : request.name().strip();

        EvaluationRun draft = new EvaluationRun(dataset, name, models,
            selected.stream().map(Question::getId).toList(), request.useCache(),
            judge, judge == null ? null : rubricKey(request.judgeRubric()),
            judge == null ? null : request.judgeInstructions());
        draft.runModelsInParallel(request.parallelModels() && models.size() > 1);
        EvaluationRun run = runs.save(draft);
        executor.submit(run.getId());
        return run;
    }

    private String available(String model) {
        String resolved = providers.resolve(model);
        if (!providers.isAvailable(resolved)) {
            throw new EvalStudioException("Model '" + resolved + "' is not available. "
                + "Start Ollama and install it with: ollama pull "
                + resolved.replaceFirst("^ollama:", ""));
        }
        return resolved;
    }

    private static String rubricKey(String rubric) {
        return Text.isBlank(rubric) ? RubricCatalog.DEFAULT : rubric;
    }

    /** Reproducible random sample (fixed seed), returned in dataset order. */
    static List<Question> sample(List<Question> all, Integer size) {
        if (size == null || size >= all.size()) return all;
        List<Question> copy = new ArrayList<>(all);
        Collections.shuffle(copy, new Random(42));
        List<Question> picked = new ArrayList<>(copy.subList(0, size));
        picked.sort(Comparator.comparing(Question::getId));
        return picked;
    }

    /** What cancel means depends on the run's current state (State pattern). */
    public RunStatus.CancelAction cancel(Long runId) {
        EvaluationRun run = get(runId);
        RunStatus.CancelAction action = run.getStatus().onCancel();
        switch (action) {
            case CANCEL_NOW -> {
                cancellations.request(runId); // the runner skips it if it picks it up right now
                if (runs.finish(runId, RunStatus.CANCELLED, LocalDateTime.now(), null)) {
                    events.publishEvent(new RunFinishedEvent(runId, run.getName(), RunStatus.CANCELLED, null));
                }
            }
            case STOP_AFTER_CURRENT_QUESTION -> cancellations.request(runId);
            case NOTHING_TO_CANCEL -> { }
        }
        return action;
    }

    @Transactional(readOnly = true)
    public EvaluationRun get(Long id) {
        return runs.findById(id).orElseThrow(() -> new NotFoundException("Run", id));
    }

    @Transactional(readOnly = true)
    public List<EvaluationRun> all() {
        return runs.findAllByOrderByCreatedAtDescIdDesc();
    }

    @Transactional(readOnly = true)
    public List<EvaluationRun> recent() {
        return runs.findTop8ByOrderByCreatedAtDescIdDesc();
    }

    @Transactional(readOnly = true)
    public List<EvaluationRun> completed() {
        return runs.findByStatusOrderByCreatedAtDescIdDesc(RunStatus.COMPLETED);
    }

    @Transactional(readOnly = true)
    public List<ModelResponse> responses(Long runId) {
        return responses.findForRun(runId);
    }

    @Transactional(readOnly = true)
    public ModelResponse response(Long responseId) {
        return responses.findDetailed(responseId).orElseThrow(() -> new NotFoundException("Response", responseId));
    }

    public long countRuns() {
        return runs.count();
    }

    public long countResponses() {
        return responses.count();
    }
}
