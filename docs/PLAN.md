# EvalStudio: Monolith Build Plan (CS5800 Final, Part 1)

EvalStudio is a modular-monolith LLM evaluation and benchmarking platform. Users upload evaluation
datasets, run them against several LLMs, score the answers automatically (including running Python
code against test cases), review borderline answers by hand, compare models and export reports.

**Ground rule: everything is built inside this existing project (`Desktop/demo`, package
`com.example.demo`).** No new project and no rewrite. The existing classes are extended, moved
into modules, or refactored in place.

---

## 0. Starting point (inspected 2026-12-06)

| Item | State |
|---|---|
| Code | ~870 lines: 18 main classes, 4 test classes, 1 Thymeleaf page |
| Tests | 12 passing in the last build (unit, service, acceptance) |
| Dataset | 5 questions hardcoded in `DatasetRepository` |
| Providers | `MockProvider`, `OllamaAdapter` (calls `llama3.2`) |
| Patterns already present | Singleton, Builder, Factory Method, Adapter, Strategy, Composite, Template Method |
| Git | **Not a repository yet** |
| Machine | M1, **8 GB RAM**, Python 3.13.5, Ollama 0.40 with `llama3.2:3b` |
| Toolchain | Java 26, Gradle 9.9.3, Spring Boot 4.2.0 |

### Dependency check (versions from the Spring Boot 4.2.0 BOM, so no version numbers needed)

| Add to `build.gradle` | Why | Managed version |
|---|---|---|
| `spring-boot-starter-data-jpa` | Entities and repositories | Hibernate 7.4.15, JPA 3.2 |
| `com.h2database:h2` (runtimeOnly) | File-based database | 2.5.252 |
| `spring-boot-h2console` (developmentOnly) | H2 web console (a separate module in Boot 4) | managed |
| `spring-boot-starter-validation` | Form and upload validation | managed |
| `spring-boot-starter-webmvc-test` (test) | MockMvc for acceptance tests (renamed in Boot 4) | managed |
| `spring-boot-starter-data-jpa-test` (test) | `@DataJpaTest` repository tests | managed |
| Chart.js | Charts | Download one `chart.umd.min.js` into `src/main/resources/static/js/` so the demo works offline |

**Gotchas for Boot 4 / AI-generated code:**
- Jackson is version 3 (3.1.8). Its packages are `tools.jackson.databind...`, **not**
  `com.fasterxml.jackson.databind...`. AI tools often generate the old imports.
- Test annotations moved packages in Boot 4 (for example `@AutoConfigureMockMvc`). Check the imports compile.
- No CSV library is managed. Recommendation: parse simple CSV in plain Java and use **JSON / JSONL
  for coding datasets**, because multi-line code inside CSV cells is fragile.
- 8 GB RAM means small models only, and one model in memory at a time.
  Run models **one after another**, not in parallel. Set `OLLAMA_MAX_LOADED_MODELS=1`.

### Models for the demo
| Model | Size | Role |
|---|---|---|
| `mock` | n/a | Deterministic, used by tests and offline demos |
| `llama3.2:3b` | 2.0 GB | Already installed, general model |
| `qwen2.5-coder:1.5b` | ~1 GB | Code-focused model, good contrast on Python questions (`ollama pull qwen2.5-coder:1.5b`) |
| `gemma3:1b` (optional) | ~0.8 GB | Third model for comparison |
| Optional cloud adapter | n/a | OpenAI-compatible API through an env-var key. Only if time allows. Never commit keys |

Use temperature 0 and a fixed `seed` in Ollama options so runs are repeatable.

---

## 1. Scope

### Must have (the cut line)
1. Persistent datasets in H2: upload CSV / JSON / JSONL, validate, browse and filter questions.
2. Three question types: **short answer**, **multiple choice**, **Python code**.
3. Evaluation runs: choose a dataset, 1 or more models, optional sample size. Runs execute in the
   background with a live progress bar and can be cancelled.
4. Scoring per question type. Python answers are **executed against test cases** in a separate
   process with a timeout.
5. Automatic verdicts PASS / FAIL / NEEDS_REVIEW, and a **human review queue** with notes and undo.
6. Run results page: summary per model, charts (accuracy by model, accuracy by category, latency),
   filterable results table, single-response detail view.
7. Model comparison: leaderboard and the questions where models disagree.
8. Export: CSV of all responses with final verdicts, plus a Markdown summary report.
9. Unit, integration and acceptance tests. Two documented refactoring passes.

### Stretch (only if the must-haves are done and tested)
- JSON export, run-to-run comparison, an LLM-as-judge scorer, the cloud adapter, a run State pattern.

### Out of scope
- Accounts and login, microservices, Kafka, separate frontend, multi-user editing.

### If behind schedule by Dec 7 noon, drop in this order
Run-to-run comparison, Markdown report (keep CSV), the third model, latency chart.

---

## 2. Architecture: modular monolith

One Spring Boot application and one deployable JAR. Inside it, code is grouped **by feature
module** instead of by technical layer. Each module exposes a small public service. Other modules
use only that service, never each other's repositories or entities directly.

```
com.example.demo
├── DemoApplication.java
├── shared/        config (properties, singleton), exceptions, @ControllerAdvice, common DTOs
├── dataset/       Dataset, Question, QuestionType, parsers, validation chain, DatasetService, DatasetController
├── inference/     LLMProvider, MockProvider, OllamaClient, OllamaAdapter, ProviderFactory,
│                  ProviderRegistry, provider decorators (timing, retry, cache), PromptBuilder
├── evaluation/    EvaluationRun, ModelResponse, EvaluationPipeline (template), RunExecutor (async),
│   └── scoring/   ScoringStrategy + ExactMatch, TokenSimilarity, Contains, MultipleChoice,
│                  CodeExecution, CompositeScore, ScorerFactory; code/PythonRunner
├── review/        ReviewDecision, ReviewCommand (+ MarkPass, MarkFail, Reopen), CommandHistory, ReviewService
├── analytics/     RunSummary, ModelLeaderboard, CategoryBreakdown, DisagreementFinder, AnalyticsService
├── export/        ReportExporter (template) + CsvExporter, MarkdownExporter
└── web/           EvalStudioFacade, DashboardController, RunController, ReviewController,
                   ExportController, ApiController (JSON for charts and progress)
```

How the modules depend on each other (no cycles):

```
web ──► EvalStudioFacade ──► dataset, evaluation, review, analytics, export
evaluation ──► dataset (read questions), inference (generate answers)
review ──► evaluation (update verdicts)
analytics, export ──► evaluation, review (read only)
shared ◄── everyone
```

### Request-to-response flow (start a run). Explained in the video.
1. Browser posts the "New run" form to `POST /runs`.
2. `RunController` calls `EvalStudioFacade.startRun(...)`, which builds a `RunRequest` with its Builder.
3. `EvaluationService` saves an `EvaluationRun` with status QUEUED and hands it to `RunExecutor`
   (a single background thread). The controller redirects to `/runs/{id}` right away.
4. `RunExecutor` runs `EvaluationPipeline.execute()` (Template Method). For each model, and for each
   question:
   1. `ProviderRegistry` returns the provider, wrapped in decorators: timing, then retry, then cache.
   2. `PromptBuilder` creates a prompt for the question type.
   3. `OllamaAdapter` turns the request into Ollama's API format and the reply back into text.
   4. `ScorerFactory` picks a strategy for the question type (Composite for short answers,
      code execution for Python).
   5. `VerdictPolicy` turns the score into PASS, FAIL or NEEDS_REVIEW.
   6. The `ModelResponse` is saved.
   7. A `ResponseEvaluatedEvent` is published (Observer).
5. Listeners react to the event. `RunProgressTracker` updates the counts, and `ReviewQueueListener`
   adds NEEDS_REVIEW items to the queue.
6. The run page polls `GET /api/runs/{id}/progress` every 2 seconds. When the run is COMPLETED, it
   loads `/api/runs/{id}/summary` and draws the Chart.js charts.

---

## 3. Data model (JPA entities, H2 file database at `./data/evalstudio`)

| Entity | Key fields |
|---|---|
| `Dataset` | id, name, description, sourceFileName, createdAt, questions (one-to-many) |
| `Question` | id, dataset, externalId, category, type (SHORT_ANSWER / MULTIPLE_CHOICE / CODE_PYTHON), prompt, expectedAnswer, choices, testCode, difficulty |
| `EvaluationRun` | id, dataset, name, status (QUEUED / RUNNING / COMPLETED / FAILED / CANCELLED), modelNames (element collection), sampleSize, temperature, totalTasks, completedTasks, createdAt, startedAt, finishedAt, errorMessage |
| `ModelResponse` | id, run, question, modelName, responseText, extractedAnswer, latencyMs, errorMessage, exactMatch, similarity, overallScore, executionOutput, autoVerdict, finalVerdict |
| `ReviewDecision` | id, response, previousVerdict, newVerdict, note, decidedAt (an audit trail, so undo is possible) |

Add `data/` to `.gitignore`. Seed 2 sample datasets on first start if the database is empty.

### Dataset file format
CSV header: `id,category,type,prompt,expected_answer,choices,test_code`

JSON / JSONL: one object per question with the same fields, for example:
```json
{"id":"PY-03","category":"strings","type":"CODE_PYTHON",
 "prompt":"Write a function is_palindrome(s) that ignores case and spaces.",
 "test_code":"assert is_palindrome('Never odd or even')\nassert not is_palindrome('abc')"}
```

### Sample datasets (in `src/main/resources/samples/`, also downloadable from the upload page)
- `cs-fundamentals.csv`: about 20 short-answer and multiple-choice questions (extends the current 5).
- `python-coding.jsonl`: about 10 Python problems with test asserts.
- Optional "real benchmark" subset: 10–20 problems converted from **HumanEval** and **GSM8K**.
  Both are published under the MIT license; confirm before including, and credit them in the README.

Keep demo runs to roughly 20–30 questions. 3 models × 500 questions on a 3B local model would take
over an hour.

---

## 4. Evaluation engine

| Question type | How it is scored |
|---|---|
| SHORT_ANSWER | `CompositeScore` (weighted) of normalized exact match, token similarity and "contains expected answer" |
| MULTIPLE_CHOICE | Pull the chosen letter from the reply with a regex (handles "B", "(B)", "Answer: B"), then exact match |
| CODE_PYTHON | Pull the code block out of the reply, put it together with `test_code`, run it with `python3 -I` in a fresh temp folder with a 5-second timeout and output size limit. Pass only if the exit code is 0. Save stdout and stderr |

**Verdict policy** (thresholds go in `application.properties`):
- PASS: score ≥ 0.8 (or code tests pass)
- FAIL: score < 0.4 (or tests fail)
- NEEDS_REVIEW: anything in between, timeouts, empty answers, provider errors

**Be honest about code execution in the video:** a subprocess with a timeout in a temp folder is
*isolation for a local demo*, not a security sandbox. A production system would use containers or
gVisor/Firecracker with no network access. Say this explicitly.

---

## 5. Design patterns (12 planned. Highlight 7–8 in the video)

| # | Pattern | Where | Why it fits |
|---|---|---|---|
| 1 | **Singleton** | `shared/AppConfig` (enum), kept as the single source of runtime defaults | One global configuration object. *Don't lose it while moving settings into properties* |
| 2 | **Builder** | `RunRequest.Builder` (was `EvaluationRequest`), `ReportBuilder` | Many optional run settings, validated in `build()` |
| 3 | **Factory Method** | `ProviderFactory` subclasses, `DatasetParserFactory` (by file extension) | Creating providers and parsers without the caller knowing the concrete class |
| 4 | **Adapter** | `OllamaAdapter` (+ optional `OpenAiCompatibleAdapter`) | Converts each vendor's API to the single `LLMProvider` interface |
| 5 | **Strategy** | `ScoringStrategy` and its implementations, chosen by `ScorerFactory` | Different scoring algorithms per question type, swappable |
| 6 | **Composite** | `CompositeScore` | Several scorers treated as one scorer |
| 7 | **Template Method** | `EvaluationPipeline.execute()`, `ReportExporter.export()` | Fixed order of steps, with the variable steps in subclasses |
| 8 | **Decorator** | `TimingProvider`, `RetryingProvider`, `CachingProvider` wrapping `LLMProvider` | Adds timing, retries and caching without changing the adapters |
| 9 | **Observer** | `ResponseEvaluatedEvent` / `RunCompletedEvent` with progress and review-queue listeners | The pipeline doesn't need to know who cares about progress |
| 10 | **Command** | `ReviewCommand` (`MarkPass`, `MarkFail`, `Reopen`) with `CommandHistory` for undo | Review actions become objects that can be undone and logged |
| 11 | **Chain of Responsibility** | Dataset validation: required fields → valid type → duplicate IDs → code test present | Each check is small, ordered and easy to add to |
| 12 | **Facade** | `EvalStudioFacade` | Controllers call one simple interface instead of five modules |

`PATTERNS.md` gets one section per pattern: the problem, the file and class, a short code snippet,
and why this pattern instead of a simpler choice.

---

## 6. Pages and endpoints

| Page / endpoint | Purpose |
|---|---|
| `GET /` Dashboard | Counts (datasets, runs, responses), recent runs, leaderboard chart, provider status (pings Ollama `/api/tags`) |
| `GET /datasets`, `POST /datasets/upload` | List datasets, upload a file, see the validation errors per row, download samples |
| `GET /datasets/{id}` | Questions table with category and type filters |
| `GET /runs/new`, `POST /runs` | Pick a dataset, models (unavailable ones greyed out), sample size, temperature |
| `GET /runs/{id}` | Live progress, per-model summary cards, 3 charts, results table with filters |
| `GET /runs/{id}/responses/{rid}` | Prompt, expected answer, model answer, scores, code output |
| `POST /runs/{id}/cancel` | Cancel a running evaluation |
| `GET /review`, `POST /review/{rid}` | Review queue: expected vs. actual side by side, Pass/Fail + note, Undo |
| `GET /runs/{id}/compare` | Leaderboard and the questions where models disagree |
| `GET /runs/{id}/export.csv`, `/export.md` | Downloads |
| `GET /api/runs/{id}/progress`, `/api/runs/{id}/summary`, `/api/providers` | JSON for the JavaScript on the pages |

Shared layout: one Thymeleaf fragment for header and navigation, one `static/css/app.css`, and small
`static/js/run.js` and `charts.js` files. Keep the current visual style.

---

## 7. Tests

**Unit (JUnit 6, no Spring):**
- Each scoring strategy, composite weighting, MCQ letter extraction, code-block extraction
- `PythonRunner`: pass, failing assert, syntax error, infinite loop hits the timeout
- CSV / JSON / JSONL parsers, each link in the validation chain
- Decorators: retry gives up after N attempts, cache hit skips the provider
- Review commands and undo, verdict policy thresholds, analytics calculations

**Integration:**
- `@DataJpaTest` for the repositories and the leaderboard queries
- `OllamaAdapter` against `MockRestServiceServer` (no real Ollama needed)

**Acceptance (full Spring app with MockMvc, mock provider). Named Given / When / Then:**
1. Given a valid CSV, when uploaded, then the dataset and its questions are listed.
2. Given an invalid file, when uploaded, then row-level errors are shown and nothing is saved.
3. Given a dataset, when a mock run is started, then it completes and the summary shows the expected accuracy.
4. Given a Python dataset, when run, then correct code passes and broken code fails with its error saved.
5. Given a NEEDS_REVIEW response, when the reviewer marks it PASS, then the run's accuracy updates, and Undo restores it.
6. Given a completed run, when CSV is exported, then every response and final verdict is in the file.
7. Given Ollama is not running, when the new-run page opens, then Ollama models show as unavailable.

Real-Ollama tests are tagged `@Tag("ollama")` and excluded from the default `./gradlew test`.
**The existing 12 tests are updated, not deleted**, as the UI changes. For example, the "80.0%"
mock-run check is kept against the seeded sample dataset.

---

## 8. Refactoring (two documented passes)

Git tags make the before and after provable: `v1-generated` → `v2-refactored` → `v3-features` → `v4-final`.

### Pass 1: on the existing generated code, before adding features
| # | Before (smell) | After | Benefit |
|---|---|---|---|
| R1 | Packages by technical layer (`controller`, `service`, `model`...) | Feature modules (`dataset`, `inference`, `evaluation`...) | Clear boundaries, a true modular monolith |
| R2 | `EvaluationController` calculates accuracy, latency and failures | `RunSummary` / `AnalyticsService` (Extract Class) | Thin controller, logic is unit-testable |
| R3 | `switch` on provider name in `EvaluationService` | `ProviderRegistry` filled by Spring | Add a model without editing existing code (Open/Closed) |
| R4 | `OllamaAdapter` does `new OllamaClient()` | Client passed in through the constructor | Adapter testable with a fake client |
| R5 | Ollama URL hardcoded in `AppConfig` | `application.properties` + env vars | Configure without recompiling |
| R6 | `catch (RuntimeException e)` hides the cause | Specific exceptions + `@ControllerAdvice` | Real error messages, one place for error handling |
| R7 | Dataset hardcoded in a list | JPA repository + seed file | Real persistence |
| R8 | "Failure" means `exactMatch == 0` | `Verdict` enum + `VerdictPolicy` | Explicit, configurable rules |

### Pass 2: after features (Dec 7 evening)
Look for long methods in the run executor, duplicated filtering logic in controllers, magic
thresholds and oversized templates. Fix them with tests green before and after. Write each as
before / after / benefit in `REFACTORING.md` with short code snippets.

---

## 9. Documentation to submit (`docs/` folder + README)

- **README.md**: context, features, setup (Java 26, Ollama, `ollama pull` commands, `./gradlew bootRun`), test commands, screenshots
- **requirements.md**: functional and non-functional requirements
- **Use cases**:
  - UC1 Upload dataset
  - UC2 Browse dataset
  - UC3 Configure and start a run
  - UC4 Monitor or cancel a run
  - UC5 Analyze results
  - UC6 Compare models
  - UC7 Review flagged responses
  - UC8 Export report
  - UC9 Check provider status
- **UML in PlantUML** (`docs/uml/*.puml` + PNGs):
  - Use case diagram
  - Component diagram of the modules
  - Class diagrams (inference, evaluation/scoring, review)
  - Sequence diagrams (start run, review with undo)
  - Activity diagram (evaluation pipeline)
  - State diagram (run status)
  - ER diagram
- **architecture.md**: why a modular monolith, module rules, request-to-response flow
- **PATTERNS.md**, **REFACTORING.md**
- **PROMPTS.md**: every AI prompt used, with date and what it produced (required by the assignment)

---

## 10. Build order and schedule

| When | Phase | Done when |
|---|---|---|
| Sat Dec 6 | **P0 Checkpoint**: `git init`, `.gitignore`, commit, tag `v1-generated`, start `PROMPTS.md`, pull `qwen2.5-coder:1.5b` | Tag exists, tests green |
| Sat Dec 6 | **P1 Refactor pass 1 + persistence**: R1–R8, add dependencies, entities, seed data. Tag `v2-refactored` | Old features work on the new structure, tests green |
| Sat Dec 6 | **P2 Datasets**: parsers, validation chain, upload and browse pages | Acceptance tests 1–2 pass |
| Sat night / Sun am | **P3 Runs**: multiple models, background executor, progress polling, cancel, decorators, Observer events | Acceptance test 3 passes, a real Ollama run works |
| Sun Dec 7 am | **P4 Scoring**: MCQ, Python execution, verdict policy | Acceptance test 4 passes |
| Sun Dec 7 pm | **P5 Analysis**: charts, compare, review queue with Command/undo, CSV + Markdown export. Tag `v3-features` | Acceptance tests 5–7 pass |
| Sun Dec 7 eve | **P6 Finish**: refactor pass 2, UML, docs, README. Tag `v4-final`, push to GitHub | Checklist below is complete |
| Tue Dec 9 | Record the Part 1 video segment (with Part 2) | Video under 10 minutes |

Dec 8 is reserved for Part 2 (distributed app). Dec 10 is the thesis defense.

---

## 11. Definition of done

- [ ] `./gradlew clean test` passes; `./gradlew bootRun` starts with an empty `data/` folder and seeds samples
- [ ] Upload → run on 2+ real Ollama models → review → compare → export works end to end
- [ ] Python questions are actually executed; a timeout doesn't hang the app
- [ ] Data survives an app restart (H2 file)
- [ ] 12 patterns visible in code, each documented with file and reason
- [ ] Refactoring tags and `REFACTORING.md` present
- [ ] UML, use cases, requirements, architecture, prompts committed
- [ ] GitHub repository public (or shared with the professor), README setup steps tested from a fresh clone

## 12. Part 1 video outline (under 10 minutes)

| Time | Content |
|---|---|
| 0:00–1:00 | Problem: why teams evaluate LLMs; what EvalStudio does |
| 1:00–2:30 | Architecture: module diagram, why a modular monolith, data model |
| 2:30–5:30 | Live demo: upload a dataset → run 2 models → watch progress → charts → review a flagged answer + undo → export |
| 5:30–8:30 | Code walkthrough: request-to-response flow, then 7 patterns in the code (Factory Method, Adapter, Decorator, Strategy + Composite, Template Method, Observer, Command) |
| 8:30–9:45 | Refactoring: 3 best before/after examples (R2, R3, R4) and the benefit |
