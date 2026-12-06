package com.example.demo.dataset.parse;

import com.example.demo.dataset.InvalidDatasetException;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Parses either a JSON array of question objects or JSONL (one JSON object per line).
 * Uses Jackson 3 (package tools.jackson).
 */
public class JsonDatasetParser implements DatasetParser {

    private final ObjectMapper mapper = JsonMapper.builder().build();

    @Override
    public String format() {
        return "JSON";
    }

    @Override
    public List<QuestionRow> parse(String content) {
        String text = content.strip();
        if (text.startsWith("﻿")) text = text.substring(1);
        if (text.isEmpty()) {
            throw new InvalidDatasetException("The JSON file is empty");
        }
        return text.startsWith("[") ? parseArray(text) : parseLines(text);
    }

    private List<QuestionRow> parseArray(String text) {
        try {
            QuestionJson[] items = mapper.readValue(text, QuestionJson[].class);
            List<QuestionRow> rows = new ArrayList<>();
            for (int i = 0; i < items.length; i++) {
                rows.add(items[i].toRow(i + 1));
            }
            return rows;
        } catch (JacksonException e) {
            throw new InvalidDatasetException("The JSON array could not be read: " + e.getOriginalMessage());
        }
    }

    private List<QuestionRow> parseLines(String text) {
        List<QuestionRow> rows = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        String[] lines = text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty()) continue;
            try {
                rows.add(mapper.readValue(line, QuestionJson.class).toRow(i + 1));
            } catch (JacksonException e) {
                problems.add("Line " + (i + 1) + ": not valid JSON (" + e.getOriginalMessage() + ")");
            }
        }
        if (!problems.isEmpty()) throw new InvalidDatasetException(problems);
        return rows;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record QuestionJson(
        @JsonProperty("id") Object id,
        @JsonProperty("category") String category,
        @JsonProperty("type") String type,
        @JsonProperty("prompt") @JsonAlias("question") String prompt,
        @JsonProperty("expected_answer") @JsonAlias({"expectedAnswer", "answer"}) Object expectedAnswer,
        @JsonProperty("choices") @JsonAlias("options") Object choices,
        @JsonProperty("test_code") @JsonAlias({"testCode", "tests"}) String testCode
    ) {
        QuestionRow toRow(int line) {
            return new QuestionRow(line, str(id), category, type, prompt, str(expectedAnswer),
                choicesText(), testCode);
        }

        private String choicesText() {
            if (choices instanceof List<?> list) {
                return String.join("|", list.stream().map(String::valueOf).toList());
            }
            return str(choices);
        }

        private static String str(Object value) {
            return value == null ? null : String.valueOf(value);
        }
    }
}
