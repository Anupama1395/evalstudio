package com.example.demo.evaluation.judge;

import com.example.demo.dataset.Question;
import com.example.demo.inference.LLMProvider;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The real judge: asks a language model to grade the answer with a rubric, then reads its reply. */
public class LlmJudge implements Judge {

    /** Marker the judge prompt starts with (the mock model recognises it). */
    public static final String PROMPT_MARKER = "You are an impartial judge";

    private static final Pattern SCORE = Pattern.compile("(?i)score\\s*[:=]?\\s*\\**\\s*([1-5])\\b");
    private static final Pattern REASON = Pattern.compile("(?is)reason(?:ing)?\\s*[:=]\\s*(.+)");

    private final LLMProvider model;
    private final JudgeRubric rubric;

    public LlmJudge(LLMProvider model, JudgeRubric rubric) {
        this.model = model;
        this.rubric = rubric;
    }

    @Override
    public JudgeVerdict evaluate(Question question, String answer) {
        return parse(model.generate(prompt(question, answer)));
    }

    @Override
    public String describe() {
        return model.name() + " (" + rubric.label() + ")";
    }

    String prompt(Question question, String answer) {
        return PROMPT_MARKER + """
             grading an answer written by another AI model.
            Compare the answer with the reference answer using the rubric. Give a score from 1 to 5:
            5 = fully meets the rubric, 4 = minor issues, 3 = partly right, 2 = mostly wrong, 1 = wrong or empty.

            %s
            Question: %s

            Reference answer: %s

            Answer to grade: %s

            Reply in exactly this format:
            SCORE: <1-5>
            REASON: <one or two sentences>""".formatted(rubric.toPromptText(), question.getPrompt(),
            question.getExpectedAnswer(), answer == null || answer.isBlank() ? "(empty)" : answer.strip());
    }

    /** Reads "SCORE: n" and "REASON: ..." from the reply; anything else is an unreliable verdict. */
    static JudgeVerdict parse(String reply) {
        if (reply == null) return JudgeVerdict.unreliable("The judge returned nothing.");
        Matcher score = SCORE.matcher(reply);
        if (!score.find()) {
            return JudgeVerdict.unreliable("Could not read a score from the judge's reply: " + abbreviate(reply));
        }
        Matcher reason = REASON.matcher(reply);
        String reasoning = reason.find() ? reason.group(1).strip() : "(no reason given)";
        return new JudgeVerdict(Integer.parseInt(score.group(1)), abbreviate(reasoning), true);
    }

    private static String abbreviate(String text) {
        String oneLine = text.strip().replaceAll("\\s+", " ");
        return oneLine.length() <= 400 ? oneLine : oneLine.substring(0, 397) + "...";
    }
}
