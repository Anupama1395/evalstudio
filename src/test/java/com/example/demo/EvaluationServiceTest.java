package com.example.demo;

import com.example.demo.dataset.DatasetRepository;
import com.example.demo.evaluation.*;
import com.example.demo.inference.ProviderRegistry;
import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.UnsupportedProviderException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EvaluationServiceTest {

    private final EvalStudioProperties props = EvalStudioProperties.defaults();
    private final EvaluationService service =
        new EvaluationService(new ProviderRegistry(props), new VerdictPolicy(props));

    @Test
    void mockEvaluationReturnsFiveResults() {
        EvaluationRequest request = new EvaluationRequest.Builder()
            .provider("mock")
            .cases(new DatasetRepository().findAll())
            .build();

        var results = service.execute(request);

        assertEquals(5, results.size());
        double accuracy = results.stream()
            .mapToDouble(EvaluationResult::exactMatch)
            .average().orElse(0);
        assertEquals(0.8, accuracy, 0.0001);
        assertEquals(1, results.stream().filter(r -> r.verdict() == Verdict.FAIL).count());
    }

    @Test
    void builderRejectsEmptyDataset() {
        assertThrows(IllegalArgumentException.class,
            () -> new EvaluationRequest.Builder().build());
    }

    @Test
    void unsupportedProviderIsRejected() {
        EvaluationRequest request = new EvaluationRequest.Builder()
            .provider("invalid")
            .cases(new DatasetRepository().findAll())
            .build();

        assertThrows(UnsupportedProviderException.class, () -> service.execute(request));
    }
}
