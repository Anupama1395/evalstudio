package com.example.demo.dataset;

import jakarta.persistence.*;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "question",
       uniqueConstraints = @UniqueConstraint(columnNames = {"dataset_id", "external_id"}))
public class Question {

    public static final String CHOICE_SEPARATOR = "|";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;

    @Column(name = "external_id", nullable = false, length = 64)
    private String externalId;

    @Column(length = 100)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionType type;

    @Column(nullable = false, length = 10000)
    private String prompt;

    @Column(length = 2000)
    private String expectedAnswer;

    @Column(length = 2000)
    private String choices;

    @Column(length = 10000)
    private String testCode;

    protected Question() {
    }

    public Question(String externalId, String category, QuestionType type, String prompt,
                    String expectedAnswer, String choices, String testCode) {
        this.externalId = externalId;
        this.category = category == null || category.isBlank() ? "general" : category;
        this.type = type;
        this.prompt = prompt;
        this.expectedAnswer = expectedAnswer;
        this.choices = choices;
        this.testCode = testCode;
    }

    void attachTo(Dataset dataset) {
        this.dataset = dataset;
    }

    /** Choices as a list, e.g. ["Quicksort", "Merge sort"]. */
    public List<String> getChoiceList() {
        if (choices == null || choices.isBlank()) return List.of();
        return Arrays.stream(choices.split("\\" + CHOICE_SEPARATOR))
            .map(String::strip)
            .filter(s -> !s.isEmpty())
            .toList();
    }

    public static String letterFor(int index) {
        return String.valueOf((char) ('A' + index));
    }

    /** Shown in tables: the expected answer, or a summary of the tests for code questions. */
    public String getReferenceSummary() {
        if (type == QuestionType.CODE_PYTHON) {
            long asserts = testCode == null ? 0 : testCode.lines().filter(l -> l.strip().startsWith("assert")).count();
            return asserts + " test assertion" + (asserts == 1 ? "" : "s");
        }
        if (type == QuestionType.MULTIPLE_CHOICE && expectedAnswer != null) {
            List<String> list = getChoiceList();
            int index = expectedAnswer.strip().toUpperCase().charAt(0) - 'A';
            return index >= 0 && index < list.size() ? expectedAnswer + ") " + list.get(index) : expectedAnswer;
        }
        return expectedAnswer;
    }

    public Long getId() { return id; }
    public Dataset getDataset() { return dataset; }
    public String getExternalId() { return externalId; }
    public String getCategory() { return category; }
    public QuestionType getType() { return type; }
    public String getPrompt() { return prompt; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public String getChoices() { return choices; }
    public String getTestCode() { return testCode; }
}
