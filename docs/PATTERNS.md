# EvalStudio: Design Patterns

EvalStudio uses **16 design patterns** (the assignment requires at least 7): 15 from the Gang of
Four book plus Null Object. Patterns 13–16 came with the **LLM-as-judge** feature. For each one
this page gives the problem it solves, where it is in the code, and why it fits better than the
simpler alternative. Class diagrams:
- [inference](uml/03-class-inference.png)
- [evaluation](uml/04-class-evaluation.png)
- [review, observer and facade](uml/05-class-review-observer-facade.png)
- [LLM judge (Proxy, Prototype, Null Object)](uml/12-class-judge.png)
- [run lifecycle (State)](uml/09-state-run.png)

| # | Pattern | Category | Main classes |
|---|---|---|---|
| 1 | Singleton | Creational | `shared/AppConfig` |
| 2 | Builder | Creational | `evaluation/RunRequest`, `export/RunReport` |
| 3 | Factory Method | Creational | `inference/ProviderFactory` (+ `MockFactory`, `OllamaFactory`), `SetVerdictCommand.forVerdict` |
| 4 | Adapter | Structural | `inference/OllamaAdapter` (adaptee `OllamaClient`) |
| 5 | Decorator | Structural | `inference/decorator/*` |
| 6 | Composite | Structural | `evaluation/scoring/CompositeScore` |
| 7 | Facade | Structural | `web/EvalStudioFacade` |
| 8 | Strategy | Behavioral | `ScoringStrategy` + `QuestionScorer` families |
| 9 | Template Method | Behavioral | `evaluation/EvaluationPipeline`, `export/ReportExporter` |
| 10 | Observer | Behavioral | Spring events + `RunProgressListener`, `ActivityLogListener` |
| 11 | Command | Behavioral | `review/command/*` |
| 12 | Chain of Responsibility | Behavioral | `dataset/validation/*` |
| 13 | State | Behavioral | `evaluation/RunStatus` (+ guarded updates in `RunRepository`) |
| 14 | Proxy | Structural | `evaluation/judge/JudgeProxy` |
| 15 | Prototype | Creational | `evaluation/judge/JudgeRubric`, `RubricCatalog` |
| 16 | Null Object | Behavioral (Woolf, PLoP 1997) | `evaluation/judge/NoJudge` |

---

## 1. Singleton: `AppConfig`
**Problem.** Many classes need the same default settings (Ollama URL, thresholds, Python timeout).
If each class hardcodes its own default, the values drift apart.

**Where.** `shared/AppConfig.java` is an `enum` with one constant, `INSTANCE`.
`EvalStudioProperties` falls back to it whenever a property is missing:
```java
public enum AppConfig {
    INSTANCE;
    public double defaultPassThreshold() { return 0.8; }
    ...
}
// EvalStudioProperties.Verdict
passThreshold = passThreshold > 0 ? passThreshold : AppConfig.INSTANCE.defaultPassThreshold();
```
**Why this pattern.** There must be exactly one source of defaults for the whole process. The enum
form is thread-safe and cannot be instantiated twice, even through reflection or serialization.
It also works in plain unit tests without Spring (`EvalStudioProperties.defaults()`).

## 2. Builder: `RunRequest`, `RunReport`
**Problem.** A run has a dataset, a list of models, an optional sample size, a cache flag and an
optional name. A constructor with five positional arguments is error-prone, and an invalid
request must never exist.

**Where.** `evaluation/RunRequest.java` (evolved from the prototype's `EvaluationRequest.Builder`),
used in `EvalStudioFacade.startRun`:
```java
RunRequest.builder().dataset(datasetId).models(models).sampleSize(sampleSize)
          .useCache(useCache).name(name).build();   // build() validates
```
`export/RunReport.java` uses the same pattern to assemble a report.

**Why this pattern.** The calls read clearly, optional values can be left out, and all
validation lives in `build()`. The object is immutable once built.

## 3. Factory Method: `ProviderFactory`
**Problem.** The pipeline needs an `LLMProvider` but must not know which concrete class to
create, or how to configure it (client, model name, options).

**Where.** `inference/ProviderFactory.java` declares the factory method
`abstract LLMProvider createProvider()`. Its subclasses decide what to build:
`MockFactory` creates `MockProvider`, and `OllamaFactory` creates an `OllamaAdapter`
configured with the client, model and options. `ProviderRegistry.factoryFor(name)` picks the factory.
`SetVerdictCommand.forVerdict(...)` is a second, smaller factory method: it picks the command class for a verdict.

**Why this pattern.** Adding a vendor (for example an OpenAI-compatible API) means adding one
`ProviderFactory` subclass. No caller changes, which follows the Open/Closed principle.

## 4. Adapter: `OllamaAdapter`
**Problem.** Ollama has its own API: a JSON request (model, prompt, stream, options) and a map
response with a `response` field. The rest of EvalStudio only understands
`LLMProvider.generate(String) : String`.

**Where.** `inference/OllamaAdapter.java` implements `LLMProvider` and wraps `OllamaClient`
(the adaptee). It converts the request and the response, and turns HTTP errors into
`ProviderUnavailableException`.

**Why this pattern.** The Ollama API format is contained in two classes. Tests use
`MockRestServiceServer` to check the conversion without a real server (`OllamaAdapterTest`).

## 5. Decorator: `CachingProvider`, `RetryingProvider`, `LoggingProvider`
**Problem.** Model calls need extra behavior: retries when Ollama is still loading a model,
logging of latency, and optional caching. Writing that into each provider, or creating
subclasses for every combination, would duplicate code.

**Where.** `inference/decorator/ProviderDecorator.java` is an abstract `LLMProvider` that wraps
another `LLMProvider`. `ProviderRegistry.create` stacks them:
```java
provider = new LoggingProvider(provider);
provider = new RetryingProvider(provider, settings.retryAttempts(), settings.retryBackoffMillis());
if (useCache) provider = new CachingProvider(provider, cache);
```
**Why this pattern.** Each concern is one small class. Decorators are combined at runtime (the
cache is a checkbox in the UI), and the real providers stay unchanged. `DecoratorTest` checks
each one separately.

## 6. Composite: `CompositeScore`
**Problem.** A short answer is judged by several metrics with different weights, but the code
that uses a metric should not care whether it is one metric or a combination.

**Where.** `evaluation/scoring/CompositeScore.java` *is a* `ScoringStrategy` and *contains*
`ScoringStrategy` objects. `ShortAnswerScorer` builds exact match 40%, contains 40%,
token similarity 20%:
```java
weights.put(new ExactMatch(), 0.4);
weights.put(new ContainsMatch(), 0.4);
weights.put(new TokenSimilarity(), 0.2);
overall = CompositeScore.weighted(weights);
```
**Why this pattern.** A combination can be used anywhere a single metric is expected, and
combinations can be nested. Weights are normalised automatically.

## 7. Facade: `EvalStudioFacade`
**Problem.** The web layer would otherwise depend on six services from different modules, and
each controller would need to know how they fit together (for example "build a `RunRequest`,
then call `RunService`").

**Where.** `web/EvalStudioFacade.java`. All the page controllers (including the Model arena and Playground) and the JSON API depend only on it.

**Why this pattern.** It keeps module boundaries intact: controllers never import repositories
or module internals. It gives one use-case-shaped API that is easy to explain and to test.

## 8. Strategy: `ScoringStrategy` and `QuestionScorer`
**Problem.** Different questions need different grading algorithms, chosen at runtime.

**Where.** There are two strategy families:
- `ScoringStrategy` (`ExactMatch`, `ContainsMatch`, `TokenSimilarity`, `CompositeScore`) compares two strings.
- `QuestionScorer` (`ShortAnswerScorer`, `MultipleChoiceScorer`, `CodeExecutionScorer`) grades one answer to one question.

`ScorerFactory` collects every `QuestionScorer` bean and returns the one that supports the
question's type. The pipeline calls `scorers.forType(question.getType()).score(question, answer)`.

**Why this pattern.** Adding a new question type means adding one scorer class; the pipeline
does not change. Each algorithm is unit-tested on its own.

## 9. Template Method: `EvaluationPipeline`, `ReportExporter`
**Problem.** Every run must follow the same order of steps (check cancel, build prompt, call
model, time it, score it, record it), while the individual steps can vary.

**Where.** `evaluation/EvaluationPipeline.execute()` is `final` and calls the abstract steps
`createProvider`, `buildPrompt`, `score` and `record`, plus the hooks `isCancelled` and
`forEachModel`. `LlmEvaluationPipeline` implements them; its `forEachModel` hands the per-model loop to
`ModelRunner`, so models can run in parallel without changing the template. `export/ReportExporter.export()` is a second template:
header, one entry per response, then a footer hook. `CsvExporter` and `MarkdownExporter` fill it in.

**Why this pattern.** The algorithm's skeleton is written once and cannot be broken by a
subclass. Error handling and timing live in one place.

## 10. Observer: Spring application events
**Problem.** When an answer is scored, the progress counter must change. When a run finishes, a
dataset is imported or a review is made, the activity feed must record it. The publishing code
should not know about these reactions.

**Where.**
- **Subject:** Spring's `ApplicationEventPublisher`.
- **Events:** `ResponseEvaluatedEvent`, `RunFinishedEvent`, `DatasetImportedEvent`, `ReviewDecidedEvent`.
- **Observers:** `evaluation/event/RunProgressListener` and `activity/ActivityLogListener`, using `@EventListener`.

**Why this pattern.** Publishers and observers are fully decoupled. The `activity` module
listens to three other modules without any of them depending on it. New reactions (for example
an email notification) can be added without touching the pipeline.

## 11. Command: review actions with undo
**Problem.** Reviewers change verdicts and must be able to undo mistakes. Every action must be
logged.

**Where.**
- **Command interface:** `review/command/ReviewCommand` (`execute`, `undo`, `description`).
- **Concrete commands:** `SetVerdictCommand`, with subclasses `MarkPassCommand`, `MarkFailCommand` and `ReopenCommand`.
- **Receiver:** `ReviewLedger`, which applies or reverts a verdict and writes the audit record.
- **Invoker:** `ReviewService`. It executes a command and pushes it on `CommandHistory`;
  `undoLast()` pops the last command and calls `undo()`.

**Why this pattern.** An action becomes an object that remembers what it changed (the previous
verdict and note), so undo is simple and safe. The controller does not know how verdicts are stored.

## 12. Chain of Responsibility: dataset validation
**Problem.** An upload must pass several independent checks, in order, and some failures make
later checks pointless.

**Where.** `dataset/validation/RowValidator` holds a `next` link. `validate()` runs `check()` and
passes the rows on unless `check()` returns false. `ValidationChain.standard()` builds the chain:
```java
head = new SizeLimitValidator();
head.linkWith(new RequiredFieldsValidator())
    .linkWith(new DuplicateIdValidator())
    .linkWith(new QuestionTypeValidator());
```
`RequiredFieldsValidator` stops the chain when fields are missing, so the user sees the real
problem, not a cascade of follow-up errors.

**Why this pattern.** Each rule is a small class that can be tested alone. Adding a rule means
adding one link.

## 13. State: the run lifecycle (`RunStatus`)
**Problem.** A run moves QUEUED → RUNNING → COMPLETED / FAILED / CANCELLED. Before, the rules were
scattered: `RunExecutor` set statuses with unconditional `UPDATE`s, and "cancel" meant the same
thing in every state, so a run that was still queued had to wait for the runner to pick it up
before it could be cancelled. Nothing stopped an impossible move such as CANCELLED → RUNNING.

**Where.** `evaluation/RunStatus.java`. Each constant is a state object with its own behaviour:
`nextStates()` (the allowed transitions) and `onCancel()` (what cancel means in that state):
```java
QUEUED  { nextStates() = RUNNING, CANCELLED, FAILED;   onCancel() = CANCEL_NOW }
RUNNING { nextStates() = COMPLETED, CANCELLED, FAILED; onCancel() = STOP_AFTER_CURRENT_QUESTION }
COMPLETED, FAILED, CANCELLED { nextStates() = {};      onCancel() = NOTHING_TO_CANCEL }
```
`RunService.cancel` delegates to the state (`run.getStatus().onCancel()`) instead of if/else. The
database enforces the same rules: `RunRepository.moveToRunning` and `finish` run
`UPDATE … WHERE status IN (states that may move to the target)`, computed by
`RunStatus.statesThatCanMoveTo`.

**Why this pattern.** The behaviour that depends on the state lives with the state, so a new state
(for example PAUSED) is added in one place. The guarded updates make the rules hold even when the
web thread (cancel) and the runner thread race. `RunStatusTest` and the acceptance test
`givenAQueuedRun_whenCancelled_…` check it: a queued run is cancelled at once and can never start.

## 14. Proxy: `JudgeProxy`
**Problem.** The LLM judge calls a model, which is slow and (for hosted models) costs money. Runs
without open-ended questions should never touch the judge model; a big dataset should not make
unlimited judge calls; and a judge failure should not fail the whole run.

**Where.** `evaluation/judge/JudgeProxy` implements `Judge`, like the real `LlmJudge`, and controls
access to it:
- **virtual proxy:** the real judge is created on the first open-ended answer (`Supplier<Judge>`);
- **protection proxy:** at most `evalstudio.judge.max-calls-per-run` (default 200) calls; after that, and
  when the judge throws, it returns an "unreliable" verdict that sends the answer to human review.

`JudgeFactory.forRun(run)` returns the proxy; the scorer never knows.

**Why this pattern (and not Decorator).** EvalStudio's decorators (`CachingProvider`,
`RetryingProvider`) add behaviour to every call. The proxy adds no behaviour to the judgement;
it decides whether and when the real object exists and may be called. `JudgeTest` checks lazy
creation, the budget and failure handling.

## 15. Prototype: `JudgeRubric` and `RubricCatalog`
**Problem.** Judges use rubrics (Correctness, Completeness, Clarity). A run may add its own
instruction ("be strict about terminology"). Editing a shared preset would leak that instruction
into every later run; rebuilding a rubric from scratch every time duplicates its set-up.

**Where.** `RubricCatalog` registers one prototype per rubric and `get(key)` always returns
`prototype.copy()` (a deep copy). `JudgeRubric.withInstruction(text)` returns a further copy with
the run's instruction. The run form lists `catalog.all()` (also copies).

**Why this pattern.** New rubric objects come from cloning ready-made ones, so presets can never
be changed by accident and customising one is cheap. `JudgeTest.catalogHandsOutCopiesSoPresetsNeverChange`
proves the preset is unchanged after a run customised its copy.

## 16. Null Object: `NoJudge`
**Problem.** A judge is optional. Without a pattern, every caller would need
`if (judge != null) … else …`, and forgetting one check would crash a run.

**Where.** `evaluation/judge/NoJudge` (an enum singleton) implements `Judge`. Its verdict says
"No judge model was chosen for this run" and is marked unreliable, so the answer goes to human
review. `ScoringContext.NONE` uses it, and `JudgeFactory` returns it when the run has no judge model.

**Why this pattern.** "No judge" is a real behaviour (send to review), not a missing object. The
scorer, the pipeline and the template method treat every run the same way.

---

## How the patterns were chosen
I started from the problems in the requirements, not from a list of patterns:
- **Variation in algorithms:** Strategy, Template Method.
- **Variation in object creation:** Factory Method, Builder.
- **Wrapping external systems:** Adapter.
- **Adding behavior without subclass explosion:** Decorator.
- **Part-whole structure:** Composite.
- **Undoable actions:** Command.
- **Ordered checks:** Chain of Responsibility.
- **Decoupled reactions:** Observer.
- **Module boundaries:** Facade.
- **One source of defaults:** Singleton.

- **Behaviour that depends on a lifecycle state:** State.
- **Controlling access to an expensive, optional collaborator:** Proxy.
- **Customising shared presets safely:** Prototype.
- **An optional collaborator without null checks:** Null Object.

Seven of the sixteen (Singleton, Builder, Factory Method, Adapter, Strategy, Composite, Template
Method) were already in the AI-generated prototype. The features added the other nine where a
real need appeared: five with datasets, reviews and analytics, and four with the LLM judge.
