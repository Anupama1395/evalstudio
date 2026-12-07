package com.example.demo.inference;

import com.example.demo.evaluation.judge.LlmJudge;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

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

        // Open-ended (graded by the LLM judge): good, partial and wrong answers
        ANSWERS.put("Observer design pattern", "The Observer pattern sets up a one-to-many dependency: a subject keeps "
            + "a list of observers and notifies all of them automatically when its state changes. Use it when several "
            + "objects must react to changes in another object without tight coupling, such as event listeners or UI updates.");
        ANSWERS.put("database index", "An index helps the database find rows faster, like the index of a book.");
        ANSWERS.put("difference between TCP and UDP", "TCP and UDP are two programming languages used to build websites.");
        ANSWERS.put("race condition", "A race condition happens when the result depends on the timing of threads that "
            + "access shared data and at least one writes. Prevent it by synchronising access with locks or atomic "
            + "operations, or by avoiding shared mutable state.");
        ANSWERS.put("unit tests valuable", "Unit tests catch bugs early and check small pieces of code in isolation.");
        ANSWERS.put("idempotent", "I am not sure what that means.");

        // CS Fundamentals: multiple choice
        ANSWERS.put("sorting algorithm is stable", "C");
        ANSWERS.put("O(1) average lookup", "Answer: B");
        ANSWERS.put("means Not Found", "(C) 404");
        ANSWERS.put("notifies dependents", "D");
        ANSWERS.put("filters groups after aggregation", "I think it is HAVING");
        ANSWERS.put("test-driven development", "C");
    }

    private static final Set<String> STOP_WORDS = Set.of("that", "this", "with", "from", "they", "them", "their",
        "when", "which", "while", "have", "been", "into", "each", "such", "than", "then", "also", "only", "used",
        "uses", "because", "without", "whether", "other", "more", "some", "many", "does", "very", "over", "after");

    /**
     * Mock judge: scores by how many key words of the reference answer appear in the answer.
     * Crude but deterministic, so judge results are repeatable in tests and offline demos.
     */
    static String judge(String prompt) {
        Set<String> reference = keywords(section(prompt, "Reference answer:", "Answer to grade:"));
        Set<String> answer = keywords(section(prompt, "Answer to grade:", "Reply in exactly"));
        Set<String> found = new TreeSet<>(reference);
        found.retainAll(answer);
        double recall = reference.isEmpty() ? 0 : (double) found.size() / reference.size();
        int score = recall >= 0.55 ? 5 : recall >= 0.4 ? 4 : recall >= 0.25 ? 3 : recall >= 0.1 ? 2 : 1;
        Set<String> missing = new TreeSet<>(reference);
        missing.removeAll(answer);
        String missingText = missing.stream().limit(5).reduce((a, b) -> a + ", " + b).orElse("nothing");
        return "SCORE: " + score + "\nREASON: (mock judge, keyword overlap) The answer covers " + found.size() + " of "
            + reference.size() + " key terms of the reference; missing for example: " + missingText + ".";
    }

    private static String section(String text, String start, String end) {
        int from = text.indexOf(start);
        if (from < 0) return "";
        from += start.length();
        int to = text.indexOf(end, from);
        return text.substring(from, to < 0 ? text.length() : to);
    }

    private static Set<String> keywords(String text) {
        Set<String> words = new TreeSet<>();
        Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            .filter(w -> w.length() > 3 && !STOP_WORDS.contains(w))
            .forEach(words::add);
        return words;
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
        if (prompt.startsWith(LlmJudge.PROMPT_MARKER)) {
            return judge(prompt);
        }
        for (Map.Entry<String, String> entry : ANSWERS.entrySet()) {
            if (prompt.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return "Unknown";
    }
}
