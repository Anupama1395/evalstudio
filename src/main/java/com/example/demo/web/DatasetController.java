package com.example.demo.web;

import com.example.demo.dataset.Dataset;
import com.example.demo.dataset.InvalidDatasetException;
import com.example.demo.dataset.QuestionType;
import com.example.demo.dataset.validation.QuestionTypeValidator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
    public String list(Model model) {
        model.addAttribute("active", "datasets");
        model.addAttribute("datasets", studio.datasetOverviews());
        return "datasets";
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
        byte[] body = studio.sampleFile(fileName).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
            .contentType(MediaType.TEXT_PLAIN)
            .body(body);
    }
}
