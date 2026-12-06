package com.example.demo.dataset;

import com.example.demo.shared.EvalStudioProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Loads the bundled sample datasets the first time the app starts with an empty database. */
@Component
public class SampleDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    private final DatasetService datasets;
    private final EvalStudioProperties properties;

    public SampleDataSeeder(DatasetService datasets, EvalStudioProperties properties) {
        this.datasets = datasets;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.seedSamples() || datasets.count() > 0) return;
        for (String file : DatasetService.SAMPLE_FILES) {
            datasets.importSample(file);
        }
        log.info("Seeded {} sample datasets", DatasetService.SAMPLE_FILES.size());
    }
}
