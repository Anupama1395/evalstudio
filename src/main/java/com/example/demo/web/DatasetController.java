package com.example.demo.web;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.DatasetOverview;
import com.example.demo.dataset.InvalidDatasetException;
import com.example.demo.dataset.QuestionType;
import com.example.demo.dataset.validation.QuestionTypeValidator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/datasets")
public class DatasetController {

    private final EvalStudioFacade studio;

    public DatasetController(EvalStudioFacade studio) {
        this.studio = studio;
    }

    @GetMapping
    public String list(@RequestParam(value = "q", required = false) String query,
                       @RequestParam(value = "upload", required = false) String upload,
                       Model model) {
        List<DatasetOverview> all = studio.datasetOverviews();
        model.addAttribute("active", "datasets");
        model.addAttribute("query", query);
        model.addAttribute("datasets", search(all, query));
        model.addAttribute("totalDatasets", all.size());
        model.addAttribute("showUpload", upload != null);
        return "datasets";
    }

    /** Case-insensitive match on the name, description or source file name. */
    static List<DatasetOverview> search(List<DatasetOverview> all, String query) {
        if (query == null || query.isBlank()) return all;
        String q = query.strip().toLowerCase(Locale.ROOT);
        return all.stream()
            .filter(d -> Stream.of(d.name(), d.description(), d.sourceFileName())
                .anyMatch(text -> text != null && text.toLowerCase(Locale.ROOT).contains(q)))
            .toList();
    }

    @PostMapping("/upload")
    public String upload(@RequestParam("file") MultipartFile file,
                         @RequestParam(value = "name", required = false) String name,
                         @RequestParam(value = "description", required = false) String description,
                         Model model, RedirectAttributes redirect) throws IOException {
        try {
            if (file == null || file.isEmpty()) {
                throw new InvalidDatasetException("Choose a file to upload");
            }
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            Dataset saved = studio.importDataset(name, description, file.getOriginalFilename(), content);
            redirect.addFlashAttribute("message",
                "Imported '" + saved.getName() + "' with " + saved.getQuestions().size() + " questions.");
            return "redirect:/datasets/" + saved.getId();
        } catch (InvalidDatasetException e) {
            model.addAttribute("active", "datasets");
            model.addAttribute("datasets", studio.datasetOverviews());
            model.addAttribute("totalDatasets", studio.datasetOverviews().size());
            model.addAttribute("showUpload", true);
            model.addAttribute("uploadError", e.getMessage());
            model.addAttribute("problems", e.getProblems());
            return "datasets";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @RequestParam(value = "category", required = false) String category,
                         @RequestParam(value = "type", required = false) String type,
                         Model model) {
        QuestionType questionType = QuestionTypeValidator.parse(type);
        model.addAttribute("active", "datasets");
        model.addAttribute("dataset", studio.dataset(id));
        model.addAttribute("questions", studio.questions(id, category, questionType));
        model.addAttribute("categories", studio.categories(id));
        model.addAttribute("types", QuestionType.values());
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedType", questionType);
        return "dataset";
    }

    @GetMapping("/samples/{fileName:.+}")
    public ResponseEntity<byte[]> sample(@PathVariable String fileName) {
        return Downloads.attachment(fileName, "text/plain", studio.sampleFile(fileName).getBytes(StandardCharsets.UTF_8));
    }
}
