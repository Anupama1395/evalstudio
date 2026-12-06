package com.example.demo.dataset;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "dataset")
public class Dataset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 200)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(length = 255)
    private String sourceFileName;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "dataset", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Question> questions = new ArrayList<>();

    protected Dataset() {
    }

    public Dataset(String name, String description, String sourceFileName) {
        this.name = name;
        this.description = description;
        this.sourceFileName = sourceFileName;
        this.createdAt = LocalDateTime.now();
    }

    public void addQuestion(Question question) {
        question.attachTo(this);
        questions.add(question);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getSourceFileName() { return sourceFileName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<Question> getQuestions() { return questions; }
}
