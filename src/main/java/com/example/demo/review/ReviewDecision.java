package com.example.demo.review;

import com.example.demo.evaluation.ModelResponse;
import com.example.demo.evaluation.Verdict;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Audit trail: every human decision, including ones that were later undone. */
@Entity
@Table(name = "review_decision")
public class ReviewDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "response_id")
    private ModelResponse response;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict previousVerdict;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict newVerdict;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false)
    private LocalDateTime decidedAt;

    private boolean undone;

    protected ReviewDecision() {
    }

    public ReviewDecision(ModelResponse response, Verdict previousVerdict, Verdict newVerdict, String note) {
        this.response = response;
        this.previousVerdict = previousVerdict;
        this.newVerdict = newVerdict;
        this.note = note;
        this.decidedAt = LocalDateTime.now();
    }

    public void markUndone() {
        this.undone = true;
    }

    public Long getId() { return id; }
    public ModelResponse getResponse() { return response; }
    public Verdict getPreviousVerdict() { return previousVerdict; }
    public Verdict getNewVerdict() { return newVerdict; }
    public String getNote() { return note; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public boolean isUndone() { return undone; }
}
