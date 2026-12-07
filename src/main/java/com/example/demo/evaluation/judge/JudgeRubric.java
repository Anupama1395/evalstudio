package com.example.demo.evaluation.judge;

import java.util.ArrayList;
import java.util.List;

/**
 * Design pattern: Prototype.
 *
 * A grading rubric for the LLM judge. The {@link RubricCatalog} keeps one ready-made prototype
 * per rubric; a run never edits a prototype, it gets a {@link #copy()} and customises the copy
 * (for example adds its own instructions). Copying a fully set-up rubric is simpler than
 * rebuilding it, and the shared presets can never be changed by accident.
 */
public final class JudgeRubric {

    private final String key;
    private final String label;
    private final String description;
    private final List<String> criteria;
    private final List<String> extraInstructions;

    public JudgeRubric(String key, String label, String description, List<String> criteria) {
        this(key, label, description, criteria, List.of());
    }

    private JudgeRubric(String key, String label, String description, List<String> criteria,
                        List<String> extraInstructions) {
        if (criteria.isEmpty()) throw new IllegalArgumentException("A rubric needs at least one criterion");
        this.key = key;
        this.label = label;
        this.description = description;
        this.criteria = new ArrayList<>(criteria);
        this.extraInstructions = new ArrayList<>(extraInstructions);
    }

    /** Deep copy: changing the copy never changes this rubric. */
    public JudgeRubric copy() {
        return new JudgeRubric(key, label, description, criteria, extraInstructions);
    }

    /** A copy of this rubric with one more instruction for the judge (blank text is ignored). */
    public JudgeRubric withInstruction(String instruction) {
        JudgeRubric copy = copy();
        if (instruction != null && !instruction.isBlank()) copy.extraInstructions.add(instruction.strip());
        return copy;
    }

    /** The rubric as it appears in the judge prompt. */
    public String toPromptText() {
        StringBuilder sb = new StringBuilder("Rubric: ").append(label).append('\n');
        for (int i = 0; i < criteria.size(); i++) {
            sb.append(i + 1).append(". ").append(criteria.get(i)).append('\n');
        }
        for (String extra : extraInstructions) {
            sb.append("Additional instruction: ").append(extra).append('\n');
        }
        return sb.toString();
    }

    public String key() { return key; }
    public String label() { return label; }
    public String description() { return description; }
    public List<String> criteria() { return List.copyOf(criteria); }
    public List<String> extraInstructions() { return List.copyOf(extraInstructions); }
}
