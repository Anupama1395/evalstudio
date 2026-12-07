package com.example.demo.dataset;

import com.example.demo.shared.EvalStudioProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Loads the bundled sample datasets on startup: all of them into an empty database, and any
 * sample added in a newer version (such as the open-ended set) into an existing one.
 */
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
        if (!properties.seedSamples()) return;
        int seeded = 0;
        for (String file : DatasetService.SAMPLE_FILES) {
            if (!datasets.sampleImported(file)) {
                datasets.importSample(file);
                seeded++;
            }
        }
        if (seeded > 0) log.info("Seeded {} sample datasets", seeded);
    }
}
