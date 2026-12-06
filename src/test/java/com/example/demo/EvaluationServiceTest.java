package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.service.EvaluationService;
import com.example.demo.repository.DatasetRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EvaluationServiceTest {

    @Test
    void mockEvaluationReturnsFiveResults() {

        EvaluationRequest request =
            new EvaluationRequest.Builder()
                .provider("mock")
                .cases(new DatasetRepository().findAll())
                .build();

        var results = new EvaluationService().execute(request);

        assertEquals(5, results.size());

        double accuracy = results.stream()
            .mapToDouble(EvaluationResult::exactMatch)
            .average().orElse(0);

        assertEquals(0.8, accuracy, 0.0001);
    }

    @Test
    void builderRejectsEmptyDataset() {
        assertThrows(IllegalArgumentException.class,
            () -> new EvaluationRequest.Builder().build());
    }

    @Test
    void unsupportedProviderIsRejected() {

        EvaluationRequest request =
            new EvaluationRequest.Builder()
                .provider("invalid")
                .cases(new DatasetRepository().findAll())
                .build();

        assertThrows(IllegalArgumentException.class,
            () -> new EvaluationService().execute(request));
    }
}
