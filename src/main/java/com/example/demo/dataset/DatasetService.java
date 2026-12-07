package com.example.demo.dataset;

import com.example.demo.dataset.parse.DatasetParserFactory;
import com.example.demo.dataset.parse.QuestionRow;
import com.example.demo.dataset.validation.QuestionTypeValidator;
import com.example.demo.dataset.validation.ValidationChain;
import com.example.demo.shared.NotFoundException;
import com.example.demo.shared.Text;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public entry point of the dataset module. */
@Service
public class DatasetService {

    public static final List<String> SAMPLE_FILES =
        List.of("quick-check.csv", "cs-fundamentals.csv", "python-coding.jsonl", "open-ended.csv");

    private final DatasetRepository datasets;
    private final QuestionRepository questions;
    private final ApplicationEventPublisher events;

    public DatasetService(DatasetRepository datasets, QuestionRepository questions,
                          ApplicationEventPublisher events) {
        this.datasets = datasets;
        this.questions = questions;
        this.events = events;
    }

    /** Parse, validate and save an uploaded file. Nothing is saved if any row is invalid. */
    @Transactional
    public Dataset importDataset(String name, String description, String fileName, String content) {
        List<QuestionRow> rows = DatasetParserFactory.forFileName(fileName).parse(content);

        List<String> problems = new ArrayList<>();
        ValidationChain.standard().validate(rows, problems);
        if (!problems.isEmpty()) {
            throw new InvalidDatasetException(problems);
        }

        Dataset dataset = new Dataset(uniqueName(Text.isBlank(name) ? baseName(fileName) : name.strip()),
            Text.isBlank(description) ? null : description.strip(), fileName);
        for (QuestionRow row : rows) {
            QuestionType type = QuestionTypeValidator.parse(row.type());
            String expected = row.expectedAnswer();
            if (type == QuestionType.MULTIPLE_CHOICE && expected != null) {
                expected = expected.strip().toUpperCase(Locale.ROOT);
            }
            dataset.addQuestion(new Question(row.id().strip(), row.category(), type, row.prompt(),
                expected, row.choices(), row.testCode()));
        }

        Dataset saved = datasets.save(dataset);
        events.publishEvent(new DatasetImportedEvent(saved.getId(), saved.getName(), rows.size()));
        return saved;
    }

    @Transactional
    public Dataset importSample(String fileName) {
        return importDataset(sampleTitle(fileName), "Sample dataset bundled with EvalStudio",
            fileName, readSample(fileName));
    }

    public String readSample(String fileName) {
        if (!SAMPLE_FILES.contains(fileName)) {
            throw new NotFoundException("Sample file", fileName);
        }
        try (InputStream in = new ClassPathResource("samples/" + fileName).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read sample " + fileName, e);
        }
    }

    @Transactional(readOnly = true)
    public List<DatasetOverview> overviews() {
        return datasets.findOverviews();
    }

    @Transactional(readOnly = true)
    public Dataset get(Long id) {
        return datasets.findById(id).orElseThrow(() -> new NotFoundException("Dataset", id));
    }

    @Transactional(readOnly = true)
    public List<Question> questions(Long datasetId) {
        return questions.findByDatasetIdOrderByIdAsc(datasetId);
    }

    @Transactional(readOnly = true)
    public List<Question> questions(Long datasetId, String category, QuestionType type) {
        return questions(datasetId).stream()
            .filter(q -> Text.isBlank(category) || q.getCategory().equals(category))
            .filter(q -> type == null || q.getType() == type)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<Question> questionsById(List<Long> ids) {
        return questions.findByIdInOrderByIdAsc(ids);
    }

    /** True if the bundled sample has already been imported (by its title). */
    public boolean sampleImported(String fileName) {
        return datasets.existsByName(sampleTitle(fileName));
    }

    public long count() {
        return datasets.count();
    }

    private String uniqueName(String name) {
        String candidate = name;
        int n = 2;
        while (datasets.existsByName(candidate)) {
            candidate = name + " (" + n++ + ")";
        }
        return candidate;
    }

    private static String baseName(String fileName) {
        if (fileName == null) return "Uploaded dataset";
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String sampleTitle(String fileName) {
        return switch (fileName) {
            case "quick-check.csv" -> "Quick Check (5 questions)";
            case "cs-fundamentals.csv" -> "CS Fundamentals";
            case "python-coding.jsonl" -> "Python Coding";
            case "open-ended.csv" -> "Open-ended (LLM judge)";
            default -> baseName(fileName);
        };
    }
}
