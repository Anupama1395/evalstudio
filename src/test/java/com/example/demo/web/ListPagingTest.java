package com.example.demo.web;

import com.example.demo.dataset.Dataset;
import com.example.demo.evaluation.EvaluationRun;
import com.example.demo.evaluation.RunStatus;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;

/** The paging and run filters behind the list pages. */
class ListPagingTest {

    private static final UriComponentsBuilder RUNS = UriComponentsBuilder.fromUriString("/runs?q=llama&status=COMPLETED&page=3");

    @Test
    void pagesKeepTheFiltersAndClampOutOfRangeNumbers() {
        List<Integer> rows = IntStream.rangeClosed(1, 45).boxed().toList();

        Page<Integer> second = Page.of(rows, 2, 20, RUNS);
        assertEquals(List.of(21, 22), second.items().subList(0, 2));
        assertEquals(3, second.totalPages());
        assertEquals("21–40", second.from() + "–" + second.to());
        assertEquals("/runs?q=llama&status=COMPLETED&page=3", second.link(3), "filters kept, old page replaced");

        assertEquals(3, Page.of(rows, 99, 20, RUNS).number(), "too high goes to the last page");
        assertEquals(1, Page.of(rows, -1, 20, RUNS).number(), "too low goes to the first page");
        assertEquals(5, Page.of(rows, 3, 20, RUNS).items().size());
    }

    @Test
    void emptyListsAndWindowsWithGaps() {
        Page<Integer> empty = Page.of(List.of(), null, 20, UriComponentsBuilder.fromUriString("/runs"));
        assertTrue(empty.isEmpty());
        assertEquals(0, empty.from());
        assertEquals("/runs?page=2", empty.link(2));

        Page<Integer> middle = Page.of(IntStream.range(0, 200).boxed().toList(), 6, 10, RUNS);
        assertEquals(List.of(1, 0, 4, 5, 6, 7, 8, 0, 20), middle.window(), "0 marks a gap");
    }

    @Test
    void runFilterMatchesNameDatasetOrModelAndStatus() {
        Dataset python = dataset(1L, "Python Coding");
        Dataset quick = dataset(2L, "Quick Check");
        EvaluationRun a = run(python, "Nightly", List.of("mock", "ollama:llama3.2:3b"), RunStatus.COMPLETED);
        EvaluationRun b = run(quick, "Smoke test", List.of("mock"), RunStatus.FAILED);
        List<EvaluationRun> all = List.of(a, b);

        assertEquals(List.of(a), new RunListFilter("LLAMA", null, null).apply(all), "model name, any case");
        assertEquals(List.of(b), new RunListFilter("quick", null, null).apply(all), "dataset name");
        assertEquals(List.of(b), new RunListFilter(null, RunStatus.FAILED, null).apply(all));
        assertEquals(List.of(a), new RunListFilter("  ", null, 1L).apply(all), "blank search is ignored");
        assertFalse(new RunListFilter(" ", null, null).isActive());
    }

    private static Dataset dataset(Long id, String name) {
        Dataset d = new Dataset(name, null, "f.csv");
        ReflectionTestUtils.setField(d, "id", id);
        return d;
    }

    private static EvaluationRun run(Dataset dataset, String name, List<String> models, RunStatus status) {
        EvaluationRun run = new EvaluationRun(dataset, name, models, List.of(1L), false);
        ReflectionTestUtils.setField(run, "status", status);
        return run;
    }
}
