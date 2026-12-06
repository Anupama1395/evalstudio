package com.example.demo.dataset.parse;

import com.example.demo.dataset.InvalidDatasetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses CSV with a header row (RFC 4180 style: quoted fields, "" escapes, commas and
 * line breaks inside quotes). Columns: id,category,type,prompt,expected_answer,choices,test_code
 */
public class CsvDatasetParser implements DatasetParser {

    @Override
    public String format() {
        return "CSV";
    }

    @Override
    public List<QuestionRow> parse(String content) {
        List<Record> records = readRecords(content);
        if (records.isEmpty()) {
            throw new InvalidDatasetException("The CSV file is empty");
        }

        Map<String, Integer> header = new HashMap<>();
        List<String> names = records.getFirst().fields();
        for (int i = 0; i < names.size(); i++) {
            header.put(names.get(i).strip().toLowerCase(Locale.ROOT).replace(' ', '_'), i);
        }
        for (String required : List.of("id", "type", "prompt")) {
            if (!header.containsKey(required)) {
                throw new InvalidDatasetException("The CSV header is missing the '" + required
                    + "' column. Expected: id,category,type,prompt,expected_answer,choices,test_code");
            }
        }

        List<QuestionRow> rows = new ArrayList<>();
        for (Record record : records.subList(1, records.size())) {
            List<String> f = record.fields();
            if (f.stream().allMatch(String::isBlank)) continue;
            rows.add(new QuestionRow(
                record.line(),
                get(f, header, "id"),
                get(f, header, "category"),
                get(f, header, "type"),
                get(f, header, "prompt"),
                get(f, header, "expected_answer"),
                get(f, header, "choices"),
                get(f, header, "test_code")));
        }
        return rows;
    }

    private static String get(List<String> fields, Map<String, Integer> header, String column) {
        Integer index = header.get(column);
        if (index == null || index >= fields.size()) return null;
        String value = fields.get(index);
        return value.isBlank() ? null : value.strip();
    }

    private record Record(int line, List<String> fields) {}

    /** Small state machine that splits CSV text into records and fields. */
    private static List<Record> readRecords(String text) {
        List<Record> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int line = 1;
        int recordStartLine = 1;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    if (c == '\n') line++;
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                fields.add(field.toString());
                field.setLength(0);
                records.add(new Record(recordStartLine, List.copyOf(fields)));
                fields.clear();
                line++;
                recordStartLine = line;
            } else if (c != '﻿') {
                field.append(c);
            }
        }
        if (inQuotes) {
            throw new InvalidDatasetException("Line " + recordStartLine + ": a quoted field is never closed");
        }
        if (field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(new Record(recordStartLine, List.copyOf(fields)));
        }
        return records;
    }
}
