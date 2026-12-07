package com.example.demo.evaluation;

import com.example.demo.shared.EvalStudioException;
import com.example.demo.shared.EvalStudioProperties;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Runs one task per model, either one model after another or several at the same time.
 * <p>
 * Used by runs (each model's question loop is one task) and by the Playground (each model's
 * answer is one task). Parallel work goes to one shared, bounded pool
 * ({@code evalstudio.parallel.max-models}, default 3), so however many runs or Playground
 * requests arrive, at most that many models are asked at once: a small laptop never has more
 * models in memory than it was configured for. Results always come back in the models' order,
 * and a task's exception is rethrown to the caller exactly as in the sequential case.
 */
@Component
public class ModelRunner {

    private final int maxParallel;
    private final ExecutorService pool;

    public ModelRunner(EvalStudioProperties properties) {
        this.maxParallel = properties.parallel().maxModels();
        AtomicInteger counter = new AtomicInteger();
        this.pool = Executors.newFixedThreadPool(maxParallel, r -> {
            Thread t = new Thread(r, "evalstudio-model-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    public int maxParallel() {
        return maxParallel;
    }

    /** Applies {@code task} to every model and returns the results in the same order. */
    public <T> List<T> map(List<String> models, boolean parallel, Function<String, T> task) {
        if (!parallel || models.size() < 2) {
            return models.stream().map(task).toList();
        }
        List<Future<T>> futures = new ArrayList<>();
        for (String model : models) {
            futures.add(pool.submit(() -> task.apply(model)));
        }
        List<T> results = new ArrayList<>();
        try {
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } catch (InterruptedException e) {
            futures.forEach(f -> f.cancel(true));
            Thread.currentThread().interrupt();
            throw new EvalStudioException("Interrupted while the models were answering");
        } catch (ExecutionException e) {
            futures.forEach(f -> f.cancel(true));
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            if (e.getCause() instanceof Error error) throw error;
            throw new EvalStudioException("A model task failed: " + e.getCause());
        }
    }

    @PreDestroy
    public void shutdown() {
        pool.shutdownNow();
    }
}
