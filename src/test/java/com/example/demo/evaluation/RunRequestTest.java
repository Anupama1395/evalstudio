package com.example.demo.evaluation;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RunRequestTest {

    @Test
    void builderRejectsMissingDataset() {
        assertThrows(IllegalArgumentException.class, () -> RunRequest.builder().models(List.of("mock")).build());
    }

    @Test
    void builderRejectsNoModels() {
        assertThrows(IllegalArgumentException.class, () -> RunRequest.builder().dataset(1L).build());
    }

    @Test
    void builderRejectsBadSampleSize() {
        assertThrows(IllegalArgumentException.class,
            () -> RunRequest.builder().dataset(1L).models(List.of("mock")).sampleSize(0).build());
    }

    @Test
    void parallelSchedulingIsOffUnlessAsked() {
        assertFalse(RunRequest.builder().dataset(1L).models(List.of("mock")).build().parallelModels());
        assertTrue(RunRequest.builder().dataset(1L).models(List.of("mock", "x")).parallelModels(true).build().parallelModels());
    }

    @Test
    void builderRemovesBlankAndDuplicateModels() {
        RunRequest r = RunRequest.builder().dataset(1L).models(Arrays.asList("mock", "", null, "mock")).build();
        assertEquals(List.of("mock"), r.models());
    }
}
