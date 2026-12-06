# EvalStudio: Design Patterns

EvalStudio uses **12 GoF design patterns** (the assignment requires at least 7). For each one
this page gives the problem it solves, where it is in the code, and why it fits better than the
simpler alternative. Class diagrams:
- [inference](uml/03-class-inference.png)
- [evaluation](uml/04-class-evaluation.png)
- [review, observer and facade](uml/05-class-review-observer-facade.png)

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

**Where.** `web/EvalStudioFacade.java`. All five controllers and the JSON API depend only on it.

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
`createProvider`, `buildPrompt`, `score` and `record`, plus the hook `isCancelled`.
`LlmEvaluationPipeline` implements them. `export/ReportExporter.export()` is a second template:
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

Seven of the twelve (Singleton, Builder, Factory Method, Adapter, Strategy, Composite, Template
Method) were already in the AI-generated prototype. The new features added the other five
where a real need appeared.
