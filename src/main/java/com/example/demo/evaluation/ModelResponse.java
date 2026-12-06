package com.example.demo.evaluation;

import com.example.demo.dataset.Question;
import com.example.demo.shared.Text;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One model's answer to one question in one run, with its scores and verdicts. */
@Entity
@Table(name = "model_response", indexes = @Index(name = "idx_response_run", columnList = "run_id"))
public class ModelResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id")
    private EvaluationRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private Question question;

    @Column(nullable = false, length = 200)
    private String modelName;

    @Column(length = 20000)
    private String responseText;

    @Column(length = 10000)
    private String extractedAnswer;

    private long latencyMs;

    @Column(length = 2000)
    private String errorMessage;

    private double exactMatch;
    private double similarity;
    private double overallScore;

    @Column(length = 8000)
    private String executionOutput;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict autoVerdict;

    /** Starts equal to autoVerdict; changed by human review. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict finalVerdict;

    @Column(length = 2000)
    private String reviewNote;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected ModelResponse() {
    }

    public ModelResponse(EvaluationRun run, Question question, String modelName, String responseText,
                         long latencyMs, String errorMessage, ScoreResult score, Verdict verdict) {
        this.run = run;
        this.question = question;
        this.modelName = modelName;
        this.responseText = Text.truncate(responseText, 20000);
        this.latencyMs = latencyMs;
        this.errorMessage = Text.truncate(errorMessage, 2000);
        this.exactMatch = score.exactMatch();
        this.similarity = score.similarity();
        this.overallScore = score.overallScore();
        this.extractedAnswer = Text.truncate(score.extractedAnswer(), 10000);
        this.executionOutput = Text.truncate(score.executionOutput(), 8000);
        this.autoVerdict = verdict;
        this.finalVerdict = verdict;
        this.createdAt = LocalDateTime.now();
    }

    /** Called only by the review module. */
    public void applyReview(Verdict verdict, String note) {
        this.finalVerdict = verdict;
        this.reviewNote = Text.truncate(note, 2000);
    }

    public boolean isReviewed() {
        return finalVerdict != autoVerdict || reviewNote != null;
    }

    public Long getId() { return id; }
    public EvaluationRun getRun() { return run; }
    public Question getQuestion() { return question; }
    public String getModelName() { return modelName; }
    public String getResponseText() { return responseText; }
    public String getExtractedAnswer() { return extractedAnswer; }
    public long getLatencyMs() { return latencyMs; }
    public String getErrorMessage() { return errorMessage; }
    public double getExactMatch() { return exactMatch; }
    public double getSimilarity() { return similarity; }
    public double getOverallScore() { return overallScore; }
    public String getExecutionOutput() { return executionOutput; }
    public Verdict getAutoVerdict() { return autoVerdict; }
    public Verdict getFinalVerdict() { return finalVerdict; }
    public String getReviewNote() { return reviewNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
