# EvalStudio: Context and Requirements

## 1. Project context

Teams that build products on large language models (LLMs) must answer a simple question before
every model change: *is the new model better, worse, or just different?* Doing this by hand,
pasting questions into a chat window, does not scale and leaves no record.

EvalStudio is a local web application for AI researchers and software engineers. It turns a
dataset of questions into a repeatable benchmark:

1. Upload a dataset (short answers, multiple choice, Python coding problems).
2. Run it against one or more models.
3. Score every answer automatically, with the right method for each question type.
   Code is **executed against tests** rather than compared as text.
4. Send borderline answers to a human reviewer.
5. Compare models and export the evidence.

This mirrors the "research operations" workflow used by AI evaluation teams: automatic grading
where it is reliable, human judgement where it is not, and a complete audit trail.

**Scope decision:** Part 1 must be a monolith, so everything (web UI, business logic, persistence,
background processing) runs in one Spring Boot process. External tools (Ollama, `python3`) are
called as dependencies; they are not separate services of EvalStudio.

## 2. Stakeholders
| Stakeholder | Goal |
|---|---|
| AI engineer / researcher | Benchmark models on their own data and pick the best one |
| Human reviewer | Decide the cases automatic scoring cannot |
| Course instructor | See a well-structured monolith with patterns, tests and refactoring |

## 3. Functional requirements

| ID | Requirement | Where |
|---|---|---|
| FR1 | Upload datasets as CSV, JSON array or JSONL | `DatasetController`, `parse/*` |
| FR2 | Validate every row; reject the whole file with line-numbered errors if any row is invalid | `validation/*` (Chain of Responsibility) |
| FR3 | Store datasets and questions persistently | `Dataset`, `Question`, H2 |
| FR4 | Browse a dataset and filter by category and type | `dataset.html` |
| FR5 | Support four question types: SHORT_ANSWER, MULTIPLE_CHOICE, CODE_PYTHON, OPEN_ENDED | `QuestionType`, scorers |
| FR6 | Start a run with one or more models and an optional reproducible sample size | `RunService`, `RunRequest` |
| FR7 | Show which models are available (mock always; Ollama models if installed) | `ProviderRegistry.providers()` |
| FR8 | Execute runs in the background with live progress, and allow cancel (a queued run is cancelled at once, a running one after the current question) | `RunExecutor`, `RunStatus` (State) |
| FR9 | Score short answers with a weighted composite metric | `ShortAnswerScorer`, `CompositeScore` |
| FR10 | Score multiple choice by extracting the option letter | `MultipleChoiceScorer`, `LetterExtractor` |
| FR11 | Score Python answers by running them against the dataset's asserts, with a timeout | `CodeExecutionScorer`, `PythonRunner` |
| FR12 | Assign PASS / FAIL / NEEDS_REVIEW using configurable thresholds | `VerdictPolicy` |
| FR13 | Review queue: reviewer sets PASS/FAIL with a note; every decision is audited; last decision can be undone | `review/*` (Command) |
| FR14 | Per-run summary per model: pass rate, counts, average score and latency | `AnalyticsService` |
| FR15 | Charts: pass rate by model, by category, latency | `run.html`, `app.js` |
| FR16 | Compare models: leaderboard and list of disagreements | `compare.html` |
| FR17 | Global leaderboard across completed runs | Dashboard |
| FR18 | Export a run to CSV and Markdown | `export/*` |
| FR19 | Activity feed of imports, finished runs and review actions | `activity/*` (Observer) |
| FR20 | Optional response cache to avoid repeating identical calls | `CachingProvider` |
| FR21 | Grade open-ended answers with an LLM judge: choose a judge model, a rubric (Correctness, Completeness, Clarity) and an optional extra instruction per run | `evaluation/judge/*`, `JudgeScorer` |
| FR22 | Show the judge's score (1–5) and reasoning on each answer and in exports; send answers to human review when there is no judge or the judge's reply is unusable | `response.html`, `MarkdownExporter`, `NoJudge` |
| FR23 | Limit the number of judge calls per run | `JudgeProxy`, `evalstudio.judge.max-calls-per-run` |
| FR24 | Model arena: compare two models head to head on their shared questions (wins, ties, per category, deciding questions), across all runs or one run | `HeadToHead`, `arena.html` |
| FR25 | Playground: send one prompt to up to six models, show the answers side by side with latency, and score them when an expected answer is given; nothing is saved | `PlaygroundService`, `playground.html` |
| FR26 | Run the selected models in parallel (opt-in per run and in the Playground), at most `evalstudio.parallel.max-models` at once, keeping results in model order; the run page shows how it was scheduled | `ModelRunner`, `EvaluationPipeline.forEachModel`, `run-new.html`, `run.html` |

## 4. Non-functional requirements

| ID | Requirement | How it is met |
|---|---|---|
| NFR1 | Single deployable unit | One Spring Boot JAR (`./gradlew bootJar`) |
| NFR2 | Persistence survives restarts | H2 file database in `./data` |
| NFR3 | Repeatable results | temperature 0, fixed seed, fixed-seed sampling, deterministic mock |
| NFR4 | Responsive UI during long runs | Background worker thread + polling |
| NFR5 | Runs on an 8 GB laptop | One run at a time; models one after another by default (parallel is opt-in and capped at 3); small models |
| NFR6 | Robust to model failures | Retry decorator; failures recorded per answer, never crash a run |
| NFR7 | Safe handling of untrusted code (demo level) | Separate process, `-I` isolated mode, temp folder, minimal env, timeout, output limit |
| NFR8 | Maintainability | Feature modules, Facade, patterns, 2 refactoring passes |
| NFR9 | Testability | 122 automated tests; no LLM needed for the default test run (the mock model also acts as a deterministic judge) |
| NFR10 | Configurable without recompiling | `application.properties` with Singleton fallbacks |
| NFR11 | Bounded cost of AI grading | Judge created lazily and limited to a call budget per run (Proxy) |
| NFR12 | Usability | Sidebar navigation on every page; search, filters and paging on runs, datasets and answers; live progress; clear empty, loading and error states |

## 5. Constraints and assumptions
- One local user; no login.
- Small local models answer in seconds, so demo datasets are 5 to 20 questions.
- Code questions are Python only.
