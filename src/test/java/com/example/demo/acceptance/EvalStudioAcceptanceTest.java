package com.example.demo.acceptance;

import com.example.demo.analytics.AnalyticsService;
import com.example.demo.dataset.DatasetOverview;
import com.example.demo.dataset.DatasetService;
import com.example.demo.evaluation.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Acceptance tests: each test is one user story from the use cases, run against the whole
 * application (web layer, services, H2 database, background runner, Python execution).
 * The deterministic mock model stands in for an LLM so results are repeatable.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EvalStudioAcceptanceTest {

    @Autowired MockMvc mvc;
    @Autowired DatasetService datasets;
    @Autowired RunService runs;
    @Autowired AnalyticsService analytics;
    @Autowired RunRepository runRepository;

    // ---------- helpers ----------

    private Long datasetId(String name) {
        return datasets.overviews().stream().filter(d -> d.name().equals(name)).findFirst()
            .map(DatasetOverview::id).orElseThrow();
    }

    private Long startRun(Long datasetId, String... models) throws Exception {
        var request = post("/runs").param("datasetId", datasetId.toString());
        for (String m : models) request.param("models", m);
        MvcResult result = mvc.perform(request).andExpect(status().is3xxRedirection()).andReturn();
        String location = result.getResponse().getRedirectedUrl();
        return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
    }

    private EvaluationRun awaitFinished(Long runId) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(60));
        while (Instant.now().isBefore(deadline)) {
            EvaluationRun run = runs.get(runId);
            if (run.getStatus().isFinished()) return run;
            Thread.sleep(100);
        }
        fail("Run " + runId + " did not finish in time");
        return null;
    }

    private String html(String url) throws Exception {
        return mvc.perform(get(url).locale(Locale.US)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ModelResponse responseFor(Long runId, String questionId) {
        return runs.responses(runId).stream()
            .filter(r -> r.getQuestion().getExternalId().equals(questionId)).findFirst().orElseThrow();
    }

    // ---------- UC: check the dashboard and provider status ----------

    @Test
    void userCanOpenDashboard() throws Exception {
        // When the user opens the home page
        String page = html("/");
        // Then the overview and the leaderboard are shown, and the models page lists the models
        assertTrue(page.contains("EvalStudio"));
        assertTrue(page.contains("Model leaderboard"));
        assertTrue(html("/models").contains("Mock model"));
    }

    // ---------- UC1: upload a dataset ----------

    @Test
    void givenValidCsv_whenUploaded_thenDatasetAndQuestionsAreListed() throws Exception {
        String csv = """
            id,category,type,prompt,expected_answer,choices,test_code
            U1,geo,SHORT_ANSWER,What is the capital of France?,Paris,,
            U2,geo,MULTIPLE_CHOICE,Largest ocean?,B,Atlantic|Pacific|Indian,
            """;
        MvcResult result = mvc.perform(multipart("/datasets/upload")
                .file(new MockMultipartFile("file", "geography.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                .param("name", "Geography test"))
            .andExpect(status().is3xxRedirection()).andReturn();

        String page = html(result.getResponse().getRedirectedUrl());
        assertTrue(page.contains("Geography test"));
        assertTrue(page.contains("What is the capital of France?"));
        assertTrue(page.contains("B) Pacific"));
    }

    @Test
    void givenInvalidFile_whenUploaded_thenProblemsAreShownAndNothingIsSaved() throws Exception {
        int before = datasets.overviews().size();
        String csv = "id,category,type,prompt,expected_answer,choices,test_code\nX1,c,SHORT_ANSWER,,,,\nX1,c,ESSAY,p,,,\n";

        String page = mvc.perform(multipart("/datasets/upload")
                .file(new MockMultipartFile("file", "bad.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertTrue(page.contains("Nothing was saved"));
        assertTrue(page.contains("missing &#39;prompt&#39;"));
        assertEquals(before, datasets.overviews().size());
    }

    // ---------- UC3/UC4/UC5: run, monitor, analyze ----------

    @Test
    void userCanRunBenchmark() throws Exception {
        // Given the original five-question dataset
        Long runId = startRun(datasetId("Quick Check (5 questions)"), "mock");
        // When the run finishes
        assertEquals(RunStatus.COMPLETED, awaitFinished(runId).getStatus());
        // Then the run overview shows the pass rate, and the answers tab the per-answer verdicts
        assertTrue(html("/runs/" + runId).contains("80.0%"));
        String answers = html("/runs/" + runId + "?tab=answers");
        assertTrue(answers.contains(">Pass<"));
        assertTrue(answers.contains(">Fail<"));
        assertTrue(answers.contains("INSERT"));
    }

    @Test
    void givenPythonDataset_whenRun_thenCodeIsExecutedAgainstTests() throws Exception {
        Long runId = startRun(datasetId("Python Coding"), "mock");
        awaitFinished(runId);

        assertEquals(Verdict.PASS, responseFor(runId, "PY01").getFinalVerdict());
        ModelResponse buggy = responseFor(runId, "PY03");
        assertEquals(Verdict.FAIL, buggy.getFinalVerdict());
        assertTrue(buggy.getExecutionOutput().contains("AssertionError"));
        ModelResponse loop = responseFor(runId, "PY06");
        assertEquals(Verdict.NEEDS_REVIEW, loop.getFinalVerdict());
        assertTrue(loop.getExecutionOutput().contains("Timed out"));
        assertEquals(Verdict.FAIL, responseFor(runId, "PY07").getFinalVerdict());

        assertEquals(62.5, analytics.summarize(runId).models().getFirst().passRate(), 0.001);
    }

    @Test
    void givenSampleSize_whenRunStarts_thenOnlyThatManyQuestionsAreUsed() throws Exception {
        MvcResult result = mvc.perform(post("/runs")
                .param("datasetId", datasetId("CS Fundamentals").toString())
                .param("models", "mock").param("sampleSize", "5"))
            .andExpect(status().is3xxRedirection()).andReturn();
        String location = result.getResponse().getRedirectedUrl();
        EvaluationRun run = awaitFinished(Long.valueOf(location.substring(location.lastIndexOf('/') + 1)));
        assertEquals(5, run.getQuestionIds().size());
        assertEquals(5, run.getCompletedTasks());
    }

    @Test
    void progressApiReportsFinishedRun() throws Exception {
        Long runId = startRun(datasetId("Quick Check (5 questions)"), "mock");
        awaitFinished(runId);
        mvc.perform(get("/api/runs/" + runId + "/progress"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.finished").value(true))
            .andExpect(jsonPath("$.completed").value(5))
            .andExpect(jsonPath("$.percent").value(100));
        mvc.perform(get("/api/runs/" + runId + "/summary"))
            .andExpect(jsonPath("$.models[0].passRate").value(80.0));
    }

    // ---------- UC7: review flagged answers, with undo ----------

    @Test
    void givenFlaggedAnswer_whenReviewerMarksPass_thenPassRateUpdates_andUndoRestoresIt() throws Exception {
        Long runId = startRun(datasetId("CS Fundamentals"), "mock");
        awaitFinished(runId);
        assertEquals(70.0, analytics.summarize(runId).models().getFirst().passRate(), 0.001);

        ModelResponse flagged = responseFor(runId, "CS04");
        assertEquals(Verdict.NEEDS_REVIEW, flagged.getFinalVerdict());
        assertTrue(html("/review?runId=" + runId).contains("The answer is TCP"));

        mvc.perform(post("/review/" + flagged.getId()).param("verdict", "PASS").param("note", "Correct, just verbose"))
            .andExpect(status().is3xxRedirection());
        assertEquals(Verdict.PASS, runs.response(flagged.getId()).getFinalVerdict());
        assertEquals(75.0, analytics.summarize(runId).models().getFirst().passRate(), 0.001);

        mvc.perform(post("/review/undo")).andExpect(status().is3xxRedirection());
        assertEquals(Verdict.NEEDS_REVIEW, runs.response(flagged.getId()).getFinalVerdict());
        assertEquals(70.0, analytics.summarize(runId).models().getFirst().passRate(), 0.001);
        assertTrue(html("/responses/" + flagged.getId()).contains("undone"));
    }

    // ---------- UC8: export ----------

    @Test
    void givenCompletedRun_whenCsvExported_thenEveryAnswerIsInTheFile() throws Exception {
        Long runId = startRun(datasetId("CS Fundamentals"), "mock");
        awaitFinished(runId);

        MvcResult csv = mvc.perform(get("/runs/" + runId + "/export.csv"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("evalstudio-run-")))
            .andReturn();
        List<String> lines = csv.getResponse().getContentAsString(StandardCharsets.UTF_8).lines().toList();
        assertTrue(lines.getFirst().contains("final_verdict"));
        assertEquals(21, lines.size());

        String md = mvc.perform(get("/runs/" + runId + "/export.md")).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(md.contains("## Model summary"));
    }

    // ---------- UC6: compare ----------

    @Test
    void comparePageShowsLeaderboard() throws Exception {
        Long runId = startRun(datasetId("Quick Check (5 questions)"), "mock");
        awaitFinished(runId);
        String page = html("/runs/" + runId + "/compare");
        assertTrue(page.contains("leads this run"));
        assertTrue(page.contains("Pass rate by category"));
    }

    // ---------- UC: put two models head to head in the Model Arena ----------

    @Autowired ModelResponseRepository responseRepository;

    @Test
    void givenTwoModelsOnTheSameQuestions_whenArenaOpened_thenWinsAndDecidingQuestionsAreShown() throws Exception {
        // Given a finished mock run, and a second model's answers to the same questions (all wrong)
        Long runId = startRun(datasetId("Quick Check (5 questions)"), "mock");
        awaitFinished(runId);
        for (ModelResponse r : runs.responses(runId)) {
            responseRepository.save(new ModelResponse(runs.get(runId), r.getQuestion(), "ollama:rival", "no idea", 500,
                null, new ScoreResult(0, 0, 0, "no idea", null, false), Verdict.FAIL));
        }
        long mockPasses = runs.responses(runId).stream()
            .filter(r -> r.getModelName().equals("mock") && r.getFinalVerdict() == Verdict.PASS).count();

        // When the user opens the arena for the two models
        String page = html("/arena?a=mock&b=ollama:rival");

        // Then the mock model leads with one win per question it got right
        assertTrue(page.contains("Model arena"));
        assertTrue(page.contains("Leads"));
        assertTrue(page.contains("Deciding questions"));
        assertTrue(page.contains("<div class=\"big\">" + mockPasses + "</div>"));
        assertTrue(html("/arena?a=mock&b=mock").contains("Pick two different models."));
    }

    // ---------- UC: run the models in parallel ----------

    @Test
    void givenParallelChosen_whenRunFinishes_thenEveryAnswerIsSavedAndTheRunPageSaysSo() throws Exception {
        var request = post("/runs").param("datasetId", datasetId("Quick Check (5 questions)").toString())
            .param("models", "mock").param("parallelModels", "true");
        String location = mvc.perform(request).andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        Long runId = Long.valueOf(location.substring(location.lastIndexOf('/') + 1));

        EvaluationRun run = awaitFinished(runId);
        assertEquals(RunStatus.COMPLETED, run.getStatus());
        assertEquals(5, runs.responses(runId).size());
        assertFalse(run.isParallelModels(), "a single model has nothing to run in parallel with");
        assertTrue(html("/runs/" + runId).contains("Sequential: one model after another"));
        assertTrue(html("/runs/new").contains("Run models in parallel"));
    }

    // ---------- UC: try one prompt on several models in the Playground ----------

    @Test
    void givenAPromptAndExpectedAnswer_whenAskedInPlayground_thenEachModelAnswerIsScored() throws Exception {
        assertTrue(html("/playground").contains("Ask models"));

        String page = mvc.perform(post("/playground").locale(Locale.US)
                .param("prompt", "Which data structure works in LIFO order?")
                .param("expected", "Stack")
                .param("models", "mock", "ollama:llama3.2:3b"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(page.contains("Stack"));
        assertTrue(page.contains("100%"));
        assertTrue(page.contains("This model is not available right now"));

        String parallel = mvc.perform(post("/playground").locale(Locale.US)
                .param("prompt", "Which data structure works in LIFO order?")
                .param("models", "mock", "ollama:llama3.2:3b").param("parallel", "true"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(parallel.contains("in parallel"));
        assertTrue(parallel.contains("Stack"));

        String empty = mvc.perform(post("/playground").param("prompt", " ").param("models", "mock"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(empty.contains("Type a prompt to send to the models"));
    }

    // ---------- UC9 and error handling ----------

    @Test
    void givenOllamaIsNotRunning_whenStartingARun_thenModelsAreUnavailable() throws Exception {
        assertTrue(html("/runs/new").contains("Ollama is not running"));

        String page = mvc.perform(post("/runs")
                .param("datasetId", datasetId("Quick Check (5 questions)").toString())
                .param("models", "ollama:llama3.2:3b"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(page.contains("Evaluation failed"));
        assertTrue(page.contains("is not available"));
    }

    @Test
    void invalidProviderShowsError() throws Exception {
        String page = mvc.perform(post("/runs")
                .param("datasetId", datasetId("Quick Check (5 questions)").toString())
                .param("models", "invalid"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(page.contains("Evaluation failed"));
        assertTrue(page.contains("Unsupported model provider: invalid"));
    }

    @Test
    void unknownRunShowsNotFoundPage() throws Exception {
        mvc.perform(get("/runs/999999")).andExpect(status().isNotFound());
    }

    // ---------- UC: grade open-ended answers with an LLM judge ----------

    @Test
    void givenAJudgeModel_whenRunningOpenEndedQuestions_thenTheJudgeGradesEveryAnswer() throws Exception {
        // Given the open-ended dataset, the mock model answering and the mock model judging
        MvcResult result = mvc.perform(post("/runs")
                .param("datasetId", datasetId("Open-ended (LLM judge)").toString())
                .param("models", "mock")
                .param("judgeModel", "mock")
                .param("judgeRubric", "completeness")
                .param("judgeInstructions", "Be strict about technical terms"))
            .andExpect(status().is3xxRedirection()).andReturn();
        String location = result.getResponse().getRedirectedUrl();
        Long runId = Long.valueOf(location.substring(location.lastIndexOf('/') + 1));

        // When the run finishes
        EvaluationRun run = awaitFinished(runId);

        // Then every answer carries the judge's verdict, and good and wrong answers are told apart
        assertEquals(RunStatus.COMPLETED, run.getStatus());
        assertEquals("mock", run.getJudgeModel());
        assertEquals("completeness", run.getJudgeRubric());
        List<ModelResponse> responses = runs.responses(runId);
        assertEquals(6, responses.size());
        assertTrue(responses.stream().allMatch(r -> r.getExecutionOutput().contains("Judge: mock (Completeness)")));
        assertEquals(Verdict.PASS, responseFor(runId, "OE01").getAutoVerdict(), "complete answer");
        assertEquals(Verdict.FAIL, responseFor(runId, "OE03").getAutoVerdict(), "wrong answer");
        assertEquals(Verdict.FAIL, responseFor(runId, "OE06").getAutoVerdict(), "non-answer");

        // And the response page shows the judge's reasoning
        String page = html("/responses/" + responseFor(runId, "OE01").getId());
        assertTrue(page.contains("Judge&#39;s verdict") || page.contains("Judge's verdict"));
        assertTrue(page.contains("Score: 5/5"));
    }

    @Test
    void givenNoJudge_whenRunningOpenEndedQuestions_thenAllAnswersGoToHumanReview() throws Exception {
        Long runId = startRun(datasetId("Open-ended (LLM judge)"), "mock");

        awaitFinished(runId);

        assertTrue(runs.responses(runId).stream().allMatch(r -> r.getAutoVerdict() == Verdict.NEEDS_REVIEW));
        assertTrue(responseFor(runId, "OE01").getExecutionOutput().contains("No judge model was chosen"));
    }

    // ---------- UC: cancel a run (State pattern) ----------

    @Test
    void givenAQueuedRun_whenCancelled_thenItIsCancelledAtOnceAndCannotBeCancelledAgain() {
        // Given a run that is queued (saved but not handed to the runner)
        var dataset = datasets.get(datasetId("Quick Check (5 questions)"));
        Long questionId = datasets.questions(dataset.getId()).getFirst().getId();
        EvaluationRun queued = runRepository.save(new EvaluationRun(dataset, "queued", List.of("mock"),
            List.of(questionId), false));

        // When the user cancels it, it is cancelled immediately
        assertEquals(RunStatus.CancelAction.CANCEL_NOW, runs.cancel(queued.getId()));
        assertEquals(RunStatus.CANCELLED, runs.get(queued.getId()).getStatus());

        // And a finished run can neither be cancelled again nor be started
        assertEquals(RunStatus.CancelAction.NOTHING_TO_CANCEL, runs.cancel(queued.getId()));
        assertFalse(runRepository.moveToRunning(queued.getId(), java.time.LocalDateTime.now()));
        assertEquals(RunStatus.CANCELLED, runs.get(queued.getId()).getStatus());
    }
}
