package com.example.demo.dataset.parse;

import com.example.demo.dataset.InvalidDatasetException;
import java.util.Locale;

/** Chooses the parser for an uploaded file from its extension. */
public final class DatasetParserFactory {

    private DatasetParserFactory() {
    }

    public static DatasetParser forFileName(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv")) return new CsvDatasetParser();
        if (name.endsWith(".json") || name.endsWith(".jsonl")) return new JsonDatasetParser();
        throw new InvalidDatasetException(
            "Unsupported file type '" + fileName + "'. Upload a .csv, .json or .jsonl file.");
    }
}
