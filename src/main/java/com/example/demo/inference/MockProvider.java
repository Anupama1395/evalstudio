package com.example.demo.inference;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Deterministic "model" used by tests and offline demos. It answers the bundled sample
 * questions with a fixed mix of correct, wrong and borderline answers, so every verdict
 * type (PASS, FAIL, NEEDS_REVIEW) and every scorer can be shown without a real LLM.
 */
public class MockProvider implements LLMProvider {

    public static final String NAME = "mock";

    /** Ordered: the first keyword found in the prompt wins. */
    private static final Map<String, String> ANSWERS = new LinkedHashMap<>();

    static {
        // Python coding (matched by function name)
        ANSWERS.put("add(a, b)", code("def add(a, b):\n    return a + b"));
        ANSWERS.put("is_palindrome", code("""
            def is_palindrome(s):
                cleaned = s.replace(" ", "").lower()
                return cleaned == cleaned[::-1]"""));
        ANSWERS.put("second_largest", code("""
            def second_largest(nums):
                return sorted(nums)[-2]"""));
        ANSWERS.put("fibonacci(n)", code("""
            def fibonacci(n):
                a, b = 0, 1
                for _ in range(n):
                    a, b = b, a + b
                return a"""));
        ANSWERS.put("word_count", code("""
            def word_count(text):
                counts = {}
                for word in text.lower().split():
                    counts[word] = counts.get(word, 0) + 1
                return counts"""));
        ANSWERS.put("binary_search", code("""
            def binary_search(items, target):
                low, high = 0, len(items) - 1
                while low <= high:
                    mid = (low + high) // 2
                    if items[mid] == target:
                        return mid
                    if items[mid] < target:
                        low = mid
                    else:
                        high = mid
                return -1"""));
        ANSWERS.put("reverse_words",
            "To reverse the words, split the sentence on spaces, reverse the list and join it back together.");
        ANSWERS.put("flatten(nested)", code("def flatten(nested):\n    return [x for sub in nested for x in sub]"));

        // Quick Check (the original five questions)
        ANSWERS.put("LIFO", "Stack");
        ANSWERS.put("time complexity of binary search", "O(log n)");
        ANSWERS.put("one instance", "Singleton");
        ANSWERS.put("SQL keyword retrieves", "INSERT");
        ANSWERS.put("HTTP method typically retrieves", "GET");

        // CS Fundamentals: short answers
        ANSWERS.put("FIFO", "Queue");
        ANSWERS.put("average-case time complexity of quicksort", "O(n log n)");
        ANSWERS.put("inserting into a hash table", "O(1)");
        ANSWERS.put("ordered, reliable delivery", "The answer is TCP");
        ANSWERS.put("port number for HTTPS", "443");
        ANSWERS.put("transitive dependencies", "Third normal form (3NF)");
        ANSWERS.put("converts the interface", "Adapter");
        ANSWERS.put("dynamically by wrapping", "Decorator.");
        ANSWERS.put("interchangeable algorithms", "Strategy");
        ANSWERS.put("one reason to change", "Single Responsibility Principle");
        ANSWERS.put("wait on each other forever", "Deadlock");
        ANSWERS.put("fixed time slice", "First come, first served");
        ANSWERS.put("copies a remote repository", "git clone");
        ANSWERS.put("single class or function in isolation", "unit test");

        // CS Fundamentals: multiple choice
        ANSWERS.put("sorting algorithm is stable", "C");
        ANSWERS.put("O(1) average lookup", "Answer: B");
        ANSWERS.put("means Not Found", "(C) 404");
        ANSWERS.put("notifies dependents", "D");
        ANSWERS.put("filters groups after aggregation", "I think it is HAVING");
        ANSWERS.put("test-driven development", "C");
    }

    private static String code(String body) {
        return "```python\n" + body.strip() + "\n```";
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String generate(String prompt) {
        for (Map.Entry<String, String> entry : ANSWERS.entrySet()) {
            if (prompt.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return "Unknown";
    }
}
