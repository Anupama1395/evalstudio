package com.example.demo.web;

import java.util.ArrayList;
import java.util.List;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * One page of a list shown in the UI, with the links the pagination bar needs.
 *
 * @param items      the rows on this page
 * @param number     1-based page number, clamped to the available pages
 * @param size       rows per page
 * @param total      rows across all pages
 * @param linkPrefix the current URL with every filter kept, ending in {@code page=}
 */
public record Page<T>(List<T> items, int number, int size, int total, String linkPrefix) {

    public static final int DEFAULT_SIZE = 20;

    /** Cuts {@code all} to page {@code requested}; {@code url} carries the current filters. */
    public static <T> Page<T> of(List<T> all, Integer requested, int size, UriComponentsBuilder url) {
        int pages = Math.max(1, (all.size() + size - 1) / size);
        int number = Math.min(Math.max(requested == null ? 1 : requested, 1), pages);
        int from = (number - 1) * size;
        List<T> items = all.subList(Math.min(from, all.size()), Math.min(from + size, all.size()));
        String prefix = url.cloneBuilder().replaceQueryParam("page").build().encode().toUriString();
        prefix += prefix.contains("?") ? "&page=" : "?page=";
        return new Page<>(List.copyOf(items), number, size, all.size(), prefix);
    }

    public int totalPages() { return Math.max(1, (total + size - 1) / size); }
    public boolean hasPrevious() { return number > 1; }
    public boolean hasNext() { return number < totalPages(); }
    public boolean isEmpty() { return total == 0; }
    public boolean isPaged() { return totalPages() > 1; }
    /** 1-based index of the first row on this page (0 when empty). */
    public int from() { return total == 0 ? 0 : (number - 1) * size + 1; }
    public int to() { return Math.min(number * size, total); }
    public String link(int page) { return linkPrefix + page; }

    /** Page numbers to show: the first, the last, and two on each side of the current one; 0 marks a gap. */
    public List<Integer> window() {
        List<Integer> shown = new ArrayList<>();
        int last = totalPages();
        for (int p = 1; p <= last; p++) {
            boolean near = Math.abs(p - number) <= 2;
            if (p == 1 || p == last || near) {
                shown.add(p);
            } else if (!shown.isEmpty() && shown.get(shown.size() - 1) != 0) {
                shown.add(0);
            }
        }
        return shown;
    }
}
