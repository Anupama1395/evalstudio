# EvalStudio: AI-Assisted Development Log (Prompts)

The assignment allows an LLM to do the implementation, as long as I understand and can explain
all of the code. This log records the prompts and instructions I used, what each one produced,
and how I checked the result.

**Tools:**
- An LLM chat assistant for ideation and the first prototype.
- Claude Code (Claude Opus 5.5) in the Claude desktop app for the full implementation,
  refactoring, tests and documentation, working directly in this repository.

## Phase 0: Choosing the project
**Prompt (summary):** "Help me choose two applications for my Advanced Software Engineering final
(one monolith, one distributed, 7+ design patterns each) that are also relevant to an AI
research-operations interview."

**Outcome:** I chose an LLM evaluation platform for the monolith, because it exercises
algorithms, persistence, background work and human-in-the-loop review.

## Phase 1: Prototype (tag `v1-generated`)
**Prompt (summary):** "Create a Spring Boot + Thymeleaf app called EvalStudio that evaluates LLM
answers against a small benchmark, with a mock provider and an Ollama provider, exact-match and
token-similarity scoring, at least seven design patterns, unit tests and acceptance tests."

**Outcome:** about 870 lines. It had a 5-question hardcoded dataset, mock and Ollama providers,
`ExactMatch`, `TokenSimilarity` and `CompositeScore`, a Template Method pipeline, a Builder,
Factory Method, Adapter, an enum Singleton and 12 tests.

**My check:** ran `./gradlew test` (12/12 passed) and ran the app against Ollama.

## Phase 2: Planning
**Prompt:** "Help me to plan a full monolith ... use my existing system code and update it
there, do not create separate."

I also gave a written specification:
> Build EvalStudio, a complete monolithic LLM evaluation and benchmarking platform ... upload
> real evaluation datasets, generate responses from multiple large language models, evaluate
> their correctness, analyze performance, manually review questionable responses, compare
> models and export evaluation reports ... Use a modular monolithic architecture ... Spring Data
> JPA, Thymeleaf, Chart.js, H2 file-based database, Gradle, JUnit ... Inspect the existing code
> before making changes. Preserve working functionality, create a Git checkpoint and extend the
> existing application ... Do not introduce microservices, Kafka, RabbitMQ.

**Outcome:** `docs/PLAN.md`. It covers scope with a cut line, module layout, data model,
evaluation rules per question type, 12 patterns, pages, a test plan, two refactoring passes,
the schedule and the video outline.

Key decisions I agreed with:
- Python answers are graded by **running them against tests**, not by comparing text.
- Small local models only, run one after another (8 GB RAM machine).
- Every dependency version comes from the Spring Boot 4.2 BOM, which was checked before adding anything.

## Phase 3: Checkpoint and refactoring pass 1 (tag `v2-refactored`)
**Instruction:** "Create a Git checkpoint first, then refactor the existing code before adding
features: move to feature modules, extract metrics from the controller, replace the provider
switch, inject the Ollama client, externalize configuration, replace the generic catch, and
add explicit verdicts."

**Outcome:** commit `v1-generated`, then refactorings R1–R6 and R8 (see REFACTORING.md).

**My check:** the 12 original tests passed unchanged in meaning (only package imports and
constructors changed).

## Phase 4: Feature build (tag `v3-features`)
**Instruction (summary of the plan phases):**
1. "Add JPA persistence with an H2 file database and seed the sample datasets."
2. "Dataset upload for CSV/JSON/JSONL with row-level validation using Chain of Responsibility; nothing is saved if any row is invalid."
3. "Multi-model runs on a single background thread with live progress, cancel, and restart recovery; use UPDATE queries for counters."
4. "Ollama adapter with timeouts; decorators for retry, logging and cache; temperature 0 and a fixed seed."
5. "Scoring per question type: weighted composite for short answers, option-letter extraction for multiple choice, Python execution against asserts in a subprocess with a timeout."
6. "Human review queue with the Command pattern and undo, plus an audit table."
7. "Analytics: per-model summary, category breakdown, leaderboard, disagreements; Chart.js charts served from a WebJar."
8. "CSV and Markdown export using Template Method and Builder."
9. "Facade between controllers and modules; Observer via Spring events for progress and an activity feed."
10. "Unit, integration and acceptance tests (Given/When/Then), with the mock model so tests don't need Ollama; a separate tagged test for real Ollama."

**Outcome:** the full application and 81 tests.

**My check:**
- `./gradlew test`: 81/81 passed.
- `./gradlew ollamaTest`: passed against the real `llama3.2:3b`.
- Ran a real 3-model run on the Python dataset (mock, llama3.2:3b, qwen2.5-coder:1.5b) and
  checked the progress bar, charts, review, compare and export pages.

**Problems found and fixed during the build:**
- Jackson 3 uses the package `tools.jackson`, not `com.fasterxml.jackson.databind`. The
  annotations stay in `com.fasterxml.jackson.annotation`.
- Boot 4 moved the test annotations
  (`org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`,
  `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`).
- Two eager `List` collections on one entity need `@OrderColumn`, or Hibernate fails with a
  "multiple bags" error.
- A run's progress counter must be updated with a JPQL UPDATE, because the worker thread holds
  a stale, detached copy of the run.

## Phase 5: Refactoring pass 2 (tag `v4-refactored`)
**Instruction:** "Review the new code for smells and refactor without changing behavior."

**Outcome:** P2-1 to P2-4: extract `ResponseFilter`, extract `Downloads`, move the retry backoff
to configuration, and add a factory method for review commands. One new test file.

**My check:** 83/83 tests passed.

## Phase 6: Documentation
**Instruction:** "Write the README with setup, requirements, use cases, architecture, patterns,
refactoring and prompts documents, and UML diagrams in PlantUML rendered to PNG."

**Outcome:** the `docs/` folder and 11 diagrams.

## Phase 7: LLM-as-judge and four more patterns (tag `v5-judge`)
**Instruction:** "Add LLM-as-judge grading for a new OPEN_ENDED question type: a judge model, rubric
presets and an optional per-run instruction. Use Prototype for rubric presets, Proxy to create the
judge lazily and cap its calls, Null Object when no judge is chosen, and refactor the run lifecycle
into the State pattern with guarded database updates. Keep the existing scorers unchanged.
Add a sample dataset, unit tests for each pattern and acceptance tests."

**My checks:**
- `./gradlew test`: 100/100.
- Read the judge prompt and the parser; tried replies with Markdown bold (`**SCORE: 4**`) and with no score.
- Real run in the browser on a separate copy of the app (port 8082, its own database): 2 PASS, 3 FAIL, 1 NEEDS_REVIEW; the answer page shows the judge, score and reason.

**Problems found and fixed:**
- The seeder only filled an empty database, so the new sample would never appear in an existing
  installation; it now adds missing samples.
- The mock model would have answered the judge prompt as if it were a question (the prompt
  contains the question text); judge prompts are now recognised first by their marker.

## What I verified myself
- I read every class and can explain the request-to-response flow (architecture.md §3).
- I ran all tests, the live Ollama test and a real multi-model run.
- I checked that each pattern in PATTERNS.md exists at the stated location.
