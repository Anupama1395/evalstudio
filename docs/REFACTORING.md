# EvalStudio: Refactoring Summary

There were two refactoring passes, and both are tagged in Git so the before and after can be checked:

| Pass | Diff to inspect | Applied to |
|---|---|---|
| Pass 1 | `git diff v1-generated v2-refactored` | The AI-generated prototype |
| Pass 2 | `git diff v3-features v4-refactored` | The new feature code |

Rule for both passes: change the structure, not the behavior. All tests passed before and after
each step: 12 tests in pass 1, 83 in pass 2.

## Short summary

| # | Before | After | Benefit |
|---|---|---|---|
| R1 | Packages by technical layer | Packages by feature module | Real modular monolith with clear boundaries |
| R2 | Controller calculates metrics | `RunSummary` / `AnalyticsService` | Thin controller; metrics unit-testable |
| R3 | `switch` on provider name | `ProviderRegistry` + factories | Open/Closed: add models without editing code |
| R4 | Adapter does `new OllamaClient()` | Client injected through the constructor | Adapter testable with a fake server |
| R5 | URL hardcoded in `AppConfig` | `application.properties` + Singleton defaults | Configure without recompiling |
| R6 | `catch (RuntimeException)` hides errors | Specific exceptions + `@ControllerAdvice` | Real messages; one place for errors |
| R7 | Dataset hardcoded in Java | JPA entities + seeded sample files | Real persistence and uploads |
| R8 | "Failure" means `exactMatch == 0` | `Verdict` enum + `VerdictPolicy` | Explicit, configurable rules; enables review |
| P2-1 | Filtering logic in `RunController` | `ResponseFilter` record | Controller only coordinates; filter tested |
| P2-2 | Download header code duplicated | `Downloads.attachment(...)` | One implementation (DRY) |
| P2-3 | Magic number `500` for retry backoff | Property + Singleton default | Tunable; no hidden constants |
| P2-4 | Invoker `switch` creates commands | `SetVerdictCommand.forVerdict` | Invoker depends only on the Command interface |

---

## Pass 1: on the generated prototype

### R1. Packages by layer → packages by feature
**Before:** `controller/`, `service/`, `repository/`, `model/`, `llm/`, `metrics/`, `config/`.
Adding one feature meant touching almost every package, and nothing stopped any class from using any other.

**After:** `shared/`, `dataset/`, `inference/`, `evaluation/` (+ `scoring/`), `analytics/`, `web/`.
Later, `review/`, `export/` and `activity/` were added the same way.

**Benefit:** each module groups everything about one feature, exposes one service, and can be
understood on its own. This is what makes the application a *modular* monolith.

### R2. Extract Class: metrics out of the controller
**Before** (`EvaluationController.evaluate`):
```java
double accuracy = results.stream().mapToDouble(EvaluationResult::exactMatch).average().orElse(0) * 100;
double overall  = results.stream().mapToDouble(EvaluationResult::overallScore).average().orElse(0) * 100;
double latency  = results.stream().mapToLong(EvaluationResult::latencyMs).average().orElse(0);
long failures   = results.stream().filter(r -> r.exactMatch() == 0).count();
model.addAttribute("accuracy", accuracy); ... // four more attributes
```
**After:** `model.addAttribute("summary", RunSummary.from(results));`. In the final version,
`AnalyticsService.summarize(...)` returns a `RunSummary` with one `ModelSummary` per model.

**Benefit:** the controller only handles HTTP. The calculation is a pure function with its own
unit tests (`AnalyticsServiceTest`), and the same numbers feed the page, the JSON API and the exports.

### R3. Replace Conditional with Polymorphism: provider selection
**Before** (`EvaluationService.createProvider`):
```java
ProviderFactory factory = switch (name) {
    case "mock" -> new ProviderFactory.MockFactory();
    case "ollama" -> new ProviderFactory.OllamaFactory();
    default -> throw new IllegalArgumentException("Unsupported model provider");
};
```
**After:** `ProviderRegistry` (a Spring bean) resolves names (including the `ollama` alias and
any `ollama:<model>`), chooses the factory, and adds decorators. The pipeline calls
`providers.create(model, useCache)`.

**Benefit:** new models need no code change (they are configured or discovered from Ollama).
The registry also answers "which models are available?" for the UI.

### R4. Dependency injection for the Adapter
**Before:**
```java
public class OllamaAdapter implements LLMProvider {
    private final OllamaClient client = new OllamaClient();   // hidden dependency
```
**After:**
```java
public OllamaAdapter(OllamaClient client, String model, Map<String, Object> options) { ... }
```
`OllamaClient` is a Spring bean with connect and read timeouts.

**Benefit:** the adapter can be tested against a fake HTTP server (`OllamaAdapterTest`), and one
model setting no longer means one hardcoded client.

### R5. Externalize configuration
**Before:** `AppConfig.ollamaUrl()` returned `"http://localhost:11434"`, and the model came from an environment variable.

**After:** `application.properties` (`evalstudio.ollama.*`, `evalstudio.verdict.*`,
`evalstudio.python.*`) is bound to the typed record `EvalStudioProperties`. `AppConfig` is still
the Singleton, but now it only holds fallback defaults.

**Benefit:** behavior changes without recompiling, and tests override settings in
`src/test/resources/application.properties` (for example an unreachable Ollama port).

### R6. Replace generic catch with specific exceptions
**Before:**
```java
} catch (RuntimeException e) {
    model.addAttribute("error", "Evaluation failed. Check the provider and model setup.");
}
```
Every bug, including a `NullPointerException`, was hidden behind the same message.

**After:**
- `EvalStudioException`, with subclasses `UnsupportedProviderException`,
  `ProviderUnavailableException`, `NotFoundException` and `InvalidDatasetException`.
- Controllers catch only expected errors and show the real message
  ("Evaluation failed: Unsupported model provider: invalid").
- `GlobalExceptionHandler` (`@ControllerAdvice`) maps the rest to 400, 404 or 500 pages and logs them.

**Benefit:** users see useful messages, bugs are no longer hidden, and error handling lives in one place.

### R7. Replace hardcoded data with persistence
**Before:** `DatasetRepository.findAll()` returned five `new EvaluationCase(...)` objects.

**After:** JPA entities (`Dataset`, `Question`, `EvaluationRun`, `ModelResponse`, `ReviewDecision`,
`ActivityEntry`) on an H2 file database. Sample datasets are files in
`src/main/resources/samples/`, loaded through the same import path as user uploads.

**Benefit:** real datasets, saved results and history; the samples are also validated by the real code.

### R8. Make verdicts explicit
**Before:** PASS/FAIL was computed in the template as `r.exactMatch() == 1`.

**After:** a `Verdict` enum (PASS, FAIL, NEEDS_REVIEW) and a `VerdictPolicy` with thresholds
from configuration. Later, `ModelResponse` stored both `autoVerdict` and `finalVerdict`.

**Benefit:** the rules are visible and testable. The NEEDS_REVIEW state made the human review feature possible.

---

## Pass 2: on the feature code

### P2-1. Extract `ResponseFilter` from `RunController`
**Before:**
```java
List<ModelResponse> shown = all.stream()
    .filter(r -> modelFilter == null || modelFilter.isBlank() || r.getModelName().equals(modelFilter))
    .filter(r -> verdictFilter == null || r.getFinalVerdict() == verdictFilter)
    .filter(r -> categoryFilter == null || categoryFilter.isBlank()
        || r.getQuestion().getCategory().equals(categoryFilter))
    .toList();
```
**After:** `new ResponseFilter(modelFilter, verdictFilter, categoryFilter).apply(all)`. The
record has its own test (`ResponseFilterTest`).

**Benefit:** the same smell as R2 had returned in new code. Fixing it keeps controllers thin.

### P2-2. Extract `Downloads` helper
**Before:** `RunController.export` and `DatasetController.sample` each built
`ResponseEntity` + `Content-Disposition` + content type by hand.

**After:** `Downloads.attachment(fileName, contentType, bytes)`, which also encodes non-ASCII
file names correctly.

**Benefit:** one implementation; a fix to download headers is made once.

### P2-3. Replace magic number with configuration
**Before:** `new RetryingProvider(provider, settings.retryAttempts(), 500)`.

**After:** `evalstudio.ollama.retry-backoff-millis` with a default in `AppConfig`.

**Benefit:** no hidden constants; slow machines can increase the backoff.

### P2-4. Move command creation out of the invoker
**Before:** `ReviewService.decide` had a `switch` that created `MarkPassCommand`, `MarkFailCommand` or `ReopenCommand`.

**After:** `ReviewCommand command = SetVerdictCommand.forVerdict(ledger, responseId, verdict, note);`

**Benefit:** the invoker only knows the `ReviewCommand` interface, which matches the intent of
the Command pattern. Adding a command type changes one factory method.

---

## Pass 3: with the LLM-as-judge feature (tag `v5-judge`)

### P3-1. Replace Type Code with State: `RunStatus`
**Smell.** `RunStatus` was a plain enum (a type code). The rules about it were spread over
`RunExecutor` (unconditional `markStarted` / `markFinished` updates) and `RunService.cancel`
(`if (!status.isFinished())`). A queued run could not be cancelled until the runner reached it,
and nothing prevented an illegal move such as CANCELLED → RUNNING if two threads raced.

**Refactoring.** Each status became a state object with `nextStates()` and `onCancel()`.
`RunService.cancel` asks the state what to do. The repository's updates became guarded
(`WHERE status IN :from`) with the helper methods `moveToRunning` and `finish`, so an update
that the current state does not allow changes nothing and returns false.

**Benefit.** One place defines the lifecycle; illegal transitions are impossible even under races;
a queued run is now cancelled immediately (new behaviour, covered by an acceptance test).

### P3-2. Introduce Parameter Object + hook: `ScoringContext`
**Smell.** Scorers received only `(question, answer)`. The judge depends on the run (judge model,
rubric, instructions), so it could not be passed without changing every scorer.

**Refactoring.** `QuestionScorer` got a default method `score(question, answer, ScoringContext)` that
delegates to the old one, so the three existing scorers did not change. The template method calls
a new hook `createScoringContext(run)` once per run; `LlmEvaluationPipeline` overrides it to build
the run's judge.

**Benefit.** Open/closed: the judge was added as a new `QuestionScorer` (`JudgeScorer`) plus one
hook; no existing scorer was edited.

### P3-3. Introduce Null Object: `NoJudge`
Instead of a nullable judge and `if (judge != null)` checks, runs without a judge get `NoJudge`,
whose verdict sends the answer to review.

### P3-4. Seed new samples into existing databases
`SampleDataSeeder` used to seed only an empty database, so existing installations would never get
the new open-ended sample. It now imports any bundled sample that is missing by name.

**Verification.** `./gradlew test`: 100/100 (83 before + 17 new: `RunStatusTest`, `JudgeTest`, three
acceptance scenarios). A real run of the open-ended sample with the mock model as the judge gave
2 PASS, 3 FAIL and 1 NEEDS_REVIEW, with the judge's reasoning on each answer page.

### P3-5. Bug found on a real database: enum columns that could not grow
**Problem.** The tests always start from an empty database, so they passed, but the app failed to
start on the database the demo had been using since Pass 1: `Value not permitted for column
('CODE_PYTHON', 'MULTIPLE_CHOICE', 'SHORT_ANSWER'): "OPEN_ENDED"`. Hibernate 7 stores
`@Enumerated(STRING)` fields in H2 as native `ENUM` columns that list the allowed names, and
`ddl-auto=update` never changes an existing column, so the new `QuestionType.OPEN_ENDED` was
rejected while seeding the open-ended sample. Mapping the fields as `VARCHAR` (with `@JdbcTypeCode`
or an `AttributeConverter`) did not help: Hibernate then writes the same list as a `CHECK` constraint.

**Fix.** `shared/EnumColumnUpgrade`, a startup runner ordered before every other runner, turns
`ENUM` columns into `VARCHAR(20)` (keeping the stored values) and drops `IN (...)` value-list checks.
Java still allows only real constants; the database no longer keeps a copy of the list that the
schema update cannot change. It does nothing on a database that is already up to date. The
alternative, a migration tool such as Flyway, is the production answer but was more than this
project needed.

**Verification.** `EnumColumnUpgradeTest` (2 tests) recreates the old `ENUM` column, shows it
rejects `OPEN_ENDED`, upgrades it and stores an open-ended question; it also proves a name added
in a future version is accepted. On a copy of the real demo database: all six enum columns were
upgraded, the open-ended sample was seeded, the existing runs (24/24 and 16/16) and review queue
were intact, a judged run gave the same 2 PASS / 3 FAIL / 1 NEEDS_REVIEW, and a second start
changed nothing. `./gradlew test`: 102/102.

### P3-6. Paging and filtering out of the templates
The rebuilt web UI needed search, filters and paging on three lists (runs, datasets, a run's answers).
Writing that logic into each controller and template would have repeated the same arithmetic three
times. Two small classes in `web/` hold it instead: `Page<T>` (clamps the page number, slices the
list, builds page links that keep the current filters, and the page-number window with gaps) and
`RunListFilter` (search by run, dataset or model name, plus status and dataset filters). One
Thymeleaf fragment, `pagination(page)`, renders every pager. `NavigationModel` (`@ControllerAdvice`)
gives every page the review-queue count for the sidebar, so no controller has to remember it.
`ListPagingTest` covers both classes (3 tests). `./gradlew test`: 105/105.

### P3-7. Reusing the scorer and the factories for the Model arena and Playground (tag `v7-explore`)
The Playground scores a typed answer against a typed expected answer, but `ShortAnswerScorer.score`
took a `Question` entity. Instead of building a fake `Question` or copying the scoring code, an
**Extract Method** split it: `score(String expected, String answer)` holds the logic and
`score(Question, answer)` now delegates to it, so runs and the Playground score identically.
`PlaygroundService` creates models through the same `ProviderRegistry` (Factory Method + decorators)
and decides verdicts with the same `VerdictPolicy`; `EvalStudioFacade` gained two methods, so the
controllers still talk only to the Facade.
The arena's head-to-head logic is a pure static function, `HeadToHead.of(modelA, modelB, responses)`,
fed by one fetch-joined query (`findForModels`), so it needs no database to test. `HeadToHeadTest`
(3), `PlaygroundServiceTest` (4) and two acceptance tests cover it. `./gradlew test`: 114/114.

### P3-8. A hook instead of a second pipeline for parallel runs (tag `v8-parallel`)
Running models in parallel could have meant a copy of `EvaluationPipeline.execute()` with threads in
it. Instead, **Extract Method** moved the per-model question loop into `evaluateModel(...)`, and the
loop over models became a Template Method **hook**, `forEachModel(run, evaluateModel)`, sequential by
default. `LlmEvaluationPipeline` overrides it and passes the work to a new `ModelRunner`: a bounded,
shared thread pool (`evalstudio.parallel.max-models`) that keeps results in model order and rethrows a
task's exception. The Playground uses the same `ModelRunner`, so both features share one pool and one
policy. Before turning it on, every shared collaborator was checked: `JudgeProxy` is synchronized,
`ResponseCache` is a synchronized map, the progress counter is an atomic `UPDATE`, and each Python
check gets its own temporary folder. `ModelRunnerTest` (3), `ParallelPipelineTest` (2, a latch proves
the models really overlap), `RunRequestTest` and two acceptance tests cover it. `./gradlew test`: 122/122.

## How the final code works, request to response
See [architecture.md §3](architecture.md#3-request-to-response-starting-a-run) and the sequence
diagrams [06](uml/06-sequence-start-run.png) and [07](uml/07-sequence-review-undo.png).
