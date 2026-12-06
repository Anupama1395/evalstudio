package com.example.demo.repository;

import com.example.demo.model.EvaluationCase;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class DatasetRepository {

    public List<EvaluationCase> findAll() {
        return List.of(
            new EvaluationCase("Q1",
                "Which data structure follows LIFO? Answer in one word.",
                "Stack"),
            new EvaluationCase("Q2",
                "What is the time complexity of binary search?",
                "O(log n)"),
            new EvaluationCase("Q3",
                "Which design pattern restricts a class to one instance?",
                "Singleton"),
            new EvaluationCase("Q4",
                "Which SQL keyword retrieves data?",
                "SELECT"),
            new EvaluationCase("Q5",
                "Which HTTP method typically retrieves a resource?",
                "GET")
        );
    }
}
