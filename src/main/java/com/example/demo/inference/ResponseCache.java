package com.example.demo.inference;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/** Small in-memory LRU cache of model answers, keyed by model name and prompt. */
@Component
public class ResponseCache {

    private static final int MAX_ENTRIES = 5000;

    private final Map<String, String> entries = Collections.synchronizedMap(
        new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > MAX_ENTRIES;
            }
        });
    private final AtomicLong hits = new AtomicLong();

    public String get(String model, String prompt) {
        String value = entries.get(key(model, prompt));
        if (value != null) hits.incrementAndGet();
        return value;
    }

    public void put(String model, String prompt, String answer) {
        entries.put(key(model, prompt), answer);
    }

    public long hits() {
        return hits.get();
    }

    public int size() {
        return entries.size();
    }

    private static String key(String model, String prompt) {
        return model + '\u0000' + prompt;
    }
}
