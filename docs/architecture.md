# EvalStudio: Architecture

## 1. Why a modular monolith

The assignment requires **one deployable system**. Within that rule there are two choices:

| Option | Pros | Cons |
|---|---|---|
| Classic layered monolith (`controller` / `service` / `repository` packages) | Familiar | Features are spread across every layer; any change touches many packages; no boundaries |
| **Modular monolith** (packages by feature, each with a small public service) | One JAR and one process (simple to run, test and debug); clear boundaries; a module could later become a service | Needs discipline: modules must not reach into each other's internals |

EvalStudio uses the **modular monolith**. The original prototype was layered; refactoring R1
reorganised it by feature.

Diagrams: [component](uml/02-component.png) · [deployment](uml/11-deployment.png) · [ER](uml/10-er.png) · [run states](uml/09-state-run.png) · [LLM judge](uml/12-class-judge.png)

## 2. Modules

| Module | Responsibility | Public entry point | Owns data |
|---|---|---|---|
| `dataset` | Parse, validate, store and query datasets | `DatasetService` | `dataset`, `question` |
| `inference` | Talk to models: factories, Ollama adapter, decorators, prompts | `ProviderRegistry`, `PromptBuilder` | (in-memory cache) |
| `evaluation` | Runs: lifecycle (State), background execution, pipeline, scoring, verdicts, LLM judge (`evaluation/judge`), Playground (`evaluation/playground`), parallel model scheduling (`ModelRunner`) | `RunService`, `PlaygroundService` | `evaluation_run`, `model_response` |
| `review` | Human decisions with undo and audit | `ReviewService` | `review_decision` |
| `analytics` | Summaries, leaderboard, disagreements, head to head (read only) | `AnalyticsService` | none |
| `export` | CSV and Markdown reports | `ExportService` | none |
| `activity` | Activity feed built from events | `ActivityLogListener` | `activity_entry` |
| `shared` | Configuration, exceptions, text helpers | `AppConfig`, `EvalStudioProperties` | none |
| `web` | Controllers, Facade, JSON API, error handling | `EvalStudioFacade` | none |

**Rules:**
1. Controllers only call `EvalStudioFacade`.
2. A module uses another module only through its public service. The one exception is that
   `review` and `analytics` read `ModelResponseRepository`, because they work on evaluation
   results.
3. Cross-cutting reactions (progress, activity feed) use events, so publishers do not depend on listeners.
4. Dependencies point one way: `web → facade → modules → shared`. There are no cycles.

## 3. Request to response: starting a run
Diagram: [uml/06-sequence-start-run.png](uml/06-sequence-start-run.png)

1. `POST /runs` reaches `RunController.start`.
2. The controller calls `EvalStudioFacade.startRun`, which builds a `RunRequest` with its Builder (validation happens in `build()`).
3. `RunService.startRun` resolves model names through `ProviderRegistry`, checks availability
   (asks Ollama `/api/tags`) and selects questions (an optional fixed-seed sample).
4. It saves an `EvaluationRun` with status QUEUED (committed immediately) and calls
   `RunExecutor.submit(runId)`. The browser is redirected to `/runs/{id}` straight away.
5. On the single `evalstudio-runner` thread, `RunExecutor` marks the run RUNNING and calls
   `EvaluationPipeline.execute(run, questions)`, the Template Method.
6. For each model (one after another, or on the `ModelRunner` pool when the run has *parallel models*
   on; the `forEachModel` hook decides), `ProviderRegistry.create` uses a **Factory Method** subclass to build the
   provider and wraps it in **Decorators** (cache, then retry, then logging, then the real
   provider; `OllamaAdapter` is an **Adapter**).
7. For each question: build the prompt, call the model and time it, pick the scorer
   **Strategy** for the question type (for OPEN_ENDED questions the `JudgeScorer` asks the run's
   judge, a **Proxy** around the LLM judge, or the **Null Object** `NoJudge`), apply `VerdictPolicy`, save the `ModelResponse`, and
   publish `ResponseEvaluatedEvent` (**Observer**). `RunProgressListener` increments the
   progress counter with an UPDATE statement.
8. At the end, the run is marked COMPLETED (or CANCELLED or FAILED) and `RunFinishedEvent` is
   published; `ActivityLogListener` records it.
9. The run page polls `/api/runs/{id}/progress`, reloads when the run finishes, and loads
   `/api/runs/{id}/summary` for Chart.js.

## 4. Concurrency and consistency decisions
- **One worker thread.** Runs are queued and never compete for the laptop's memory. This also
  makes progress counting simple.
- **Parallel models are opt-in and bounded.** Inside one run, models answer one after another by
  default. With *Run models in parallel*, `ModelRunner` (a fixed pool of `evalstudio.parallel.max-models`
  daemon threads, default 3) runs each model's question loop in its own thread. This is safe because
  everything the threads share is thread safe: the progress counter is an UPDATE statement, each
  answer is saved in its own transaction, `JudgeProxy` is synchronized (the judge budget stays exact),
  `ResponseCache` is a synchronized map, and every Python check runs in its own temporary folder.
- **UPDATE statements for status and progress.** The worker holds a detached copy of the run.
  Saving that copy would overwrite the counter with stale values, so `markStarted`,
  `incrementCompleted` and `markFinished` are JPQL updates.
- **Guarded status changes (State pattern).** Status updates only apply if the current status may
  move to the new one (`… WHERE status IN :from`, from `RunStatus.statesThatCanMoveTo`). Cancelling a
  queued run and the runner starting it can therefore race safely: exactly one wins.
- **The judge is per run and lazy.** `EvaluationPipeline.execute` asks a hook for a `ScoringContext`
  once per run; `JudgeFactory` returns a `JudgeProxy` whose real judge is only created when the first
  open-ended answer arrives, and which stops after a call budget.
- **Each answer is saved immediately.** A crash keeps the work done so far. On startup, runs
  left QUEUED or RUNNING are marked FAILED ("Interrupted because the application was restarted").
- **Final verdict vs. automatic verdict.** Both are stored. Analytics use the final verdict,
  so human review changes the numbers. The audit table keeps every decision.

## 5. Technology choices
| Choice | Reason |
|---|---|
| Spring Boot 4.2 + Java 26 | Course stack; dependency injection makes patterns easy to wire |
| Thymeleaf (server-side HTML) | No separate frontend deployment, which suits a monolith |
| Spring Data JPA + H2 file | Real SQL persistence with zero installation |
| Chart.js via WebJar | Served from the JAR, so it works offline |
| Ollama | Free, local, private LLM inference; easy to switch models; also usable as the judge |
| `python3` subprocess | Functional correctness for code, with a timeout |
