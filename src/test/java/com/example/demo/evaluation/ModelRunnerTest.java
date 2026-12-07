package com.example.demo.evaluation;

import com.example.demo.shared.EvalStudioProperties;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModelRunnerTest {

    private final ModelRunner runner = new ModelRunner(EvalStudioProperties.defaults());

    @AfterEach
    void stop() {
        runner.shutdown();
    }

    @Test
    void parallelTasksReallyOverlapAndResultsKeepTheModelsOrder() {
        // Each task waits until all three have started: this only finishes if they run at the same time.
        CountDownLatch allStarted = new CountDownLatch(3);
        List<String> results = runner.map(List.of("a", "b", "c"), true, model -> {
            allStarted.countDown();
            try {
                assertTrue(allStarted.await(5, TimeUnit.SECONDS), "tasks did not overlap");
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return model.toUpperCase();
        });
        assertEquals(List.of("A", "B", "C"), results);
        assertEquals(3, runner.maxParallel());
    }

    @Test
    void sequentialTasksRunOnTheCallersThreadInOrder() {
        Thread caller = Thread.currentThread();
        StringBuilder order = new StringBuilder();
        runner.map(List.of("a", "b"), false, model -> {
            assertSame(caller, Thread.currentThread());
            return order.append(model);
        });
        assertEquals("ab", order.toString());
    }

    @Test
    void aFailingTaskIsRethrownToTheCaller() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> runner.map(List.of("ok", "bad"), true, model -> {
                if (model.equals("bad")) throw new IllegalStateException("model bad failed");
                return model;
            }));
        assertEquals("model bad failed", e.getMessage());
    }
}
