package com.example.demo.dataset.parse;

import java.util.List;

/** Turns the text of an uploaded file into raw rows. */
public interface DatasetParser {

    List<QuestionRow> parse(String content);

    String format();
}
