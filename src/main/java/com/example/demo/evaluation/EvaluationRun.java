package com.example.demo.evaluation;

import com.example.demo.dataset.Dataset;
import jakarta.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "evaluation_run")
public class EvaluationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RunStatus status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "run_model", joinColumns = @JoinColumn(name = "run_id"))
    @OrderColumn(name = "position")
    @Column(name = "model_name", length = 200)
    private List<String> modelNames = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "run_question", joinColumns = @JoinColumn(name = "run_id"))
    @OrderColumn(name = "position")
    @Column(name = "question_id")
    private List<Long> questionIds = new ArrayList<>();

    private boolean useCache;
    /** Ask the models at the same time instead of one after another (null in runs saved before this option). */
    private Boolean parallelModels;
    private int totalTasks;
    private int completedTasks;

    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    @Column(length = 2000)
    private String errorMessage;

    /** Model that grades OPEN_ENDED answers; null means no judge (NoJudge). */
    @Column(length = 200)
    private String judgeModel;
    @Column(length = 40)
    private String judgeRubric;
    @Column(length = 500)
    private String judgeInstructions;

    protected EvaluationRun() {
    }

    public EvaluationRun(Dataset dataset, String name, List<String> modelNames, List<Long> questionIds,
                         boolean useCache) {
        this.dataset = dataset;
        this.name = name;
        this.modelNames = new ArrayList<>(modelNames);
        this.questionIds = new ArrayList<>(questionIds);
        this.useCache = useCache;
        this.totalTasks = modelNames.size() * questionIds.size();
        this.status = RunStatus.QUEUED;
        this.createdAt = LocalDateTime.now();
    }

    public EvaluationRun(Dataset dataset, String name, List<String> modelNames, List<Long> questionIds,
                         boolean useCache, String judgeModel, String judgeRubric, String judgeInstructions) {
        this(dataset, name, modelNames, questionIds, useCache);
        this.judgeModel = judgeModel;
        this.judgeRubric = judgeRubric;
        this.judgeInstructions = judgeInstructions;
    }

    public int getProgressPercent() {
        return totalTasks == 0 ? 100 : (int) Math.round(100.0 * completedTasks / totalTasks);
    }

    public String getDurationText() {
        if (startedAt == null) return "-";
        Duration d = Duration.between(startedAt, finishedAt != null ? finishedAt : LocalDateTime.now());
        long s = d.toSeconds();
        return s < 60 ? s + " s" : (s / 60) + " min " + (s % 60) + " s";
    }

    public Long getId() { return id; }
    public Dataset getDataset() { return dataset; }
    public String getName() { return name; }
    public RunStatus getStatus() { return status; }
    public List<String> getModelNames() { return modelNames; }
    public List<Long> getQuestionIds() { return questionIds; }
    public boolean isUseCache() { return useCache; }
    public boolean isParallelModels() { return Boolean.TRUE.equals(parallelModels); }

    /** Set before the run is saved; a run's scheduling never changes once it is queued. */
    public void runModelsInParallel(boolean parallel) { this.parallelModels = parallel; }
    public int getTotalTasks() { return totalTasks; }
    public int getCompletedTasks() { return completedTasks; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public String getErrorMessage() { return errorMessage; }
    public String getJudgeModel() { return judgeModel; }
    public String getJudgeRubric() { return judgeRubric; }
    public String getJudgeInstructions() { return judgeInstructions; }
    public boolean hasJudge() { return judgeModel != null && !judgeModel.isBlank(); }
}
