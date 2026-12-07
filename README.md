# EvalStudio: LLM Evaluation and Benchmarking Platform (Monolith)

CS5800 Advanced Software Engineering, Final Project, **Part 1: Monolith Application**
Author: Anupama Singh, Cal Poly Pomona

EvalStudio is a complete, single-deployable web application for evaluating large language models.
You upload an evaluation dataset, run it against several models (local Ollama models plus a
deterministic mock), and EvalStudio scores every answer:

- **Short answers**: a weighted composite of exact match, phrase match and token similarity.
- **Multiple choice**: extracts the chosen option letter.
- **Python code**: runs the model's code against the dataset's `assert` tests.
- **Open-ended answers**: graded from 1 to 5 by an **LLM judge** (a second model) against a reference
  answer, with a chosen rubric (Correctness, Completeness, Clarity) and an optional extra instruction.

Answers the scorers cannot decide are sent to a **human review queue**, where a reviewer can
mark them PASS or FAIL and undo the decision. Results are shown in a leaderboard, in
per-category charts and as a list of the questions where models disagree. Everything can be
exported to CSV or a Markdown report.

Two exploration pages sit on top of the results:
- **Model arena**: two models head to head on the questions both answered: wins, ties, a win
  bar per category, and the deciding questions with both answers side by side.
- **Playground**: one prompt sent to several models at once, answers shown side by side with their
  latency; add an expected answer and each one is scored with the same scorer and thresholds as a run.

Models can also be run **in parallel**: tick *Run models in parallel* on the New evaluation page (or
*Ask at the same time* in the Playground) and up to three models answer at once on a bounded thread
pool, instead of one after another. The run page says which way it ran; the Playground shows how long
you waited and how long one after another would have taken.

| | |
|---|---|
| Architecture | Modular monolith: 9 feature modules in **one** Spring Boot JAR |
| Stack | Java 26, Spring Boot 4.2 (MVC, Data JPA, Validation), Thymeleaf, H2 (file), Chart.js 4, Gradle |
| LLMs | Ollama (`llama3.2:3b`, `qwen2.5-coder:1.5b`) + a deterministic mock |
| Design patterns | 16: 15 GoF + Null Object (see [docs/PATTERNS.md](docs/PATTERNS.md)) |
| Tests | 122 automated tests: unit, integration (JPA, HTTP adapter) and acceptance (end-to-end) |
| Refactoring | Three documented passes, tagged in Git (see [docs/REFACTORING.md](docs/REFACTORING.md)) |

## Documentation

| Document | Contents |
|---|---|
| [docs/requirements.md](docs/requirements.md) | Project context, functional and non-functional requirements |
| [docs/use-cases.md](docs/use-cases.md) | Eleven use cases with main and alternative flows |
| [docs/architecture.md](docs/architecture.md) | Why a modular monolith, module rules, request-to-response flow |
| [docs/PATTERNS.md](docs/PATTERNS.md) | All 16 patterns: where they are, why they fit |
| [docs/REFACTORING.md](docs/REFACTORING.md) | Before, after and benefit for each refactoring |
| [docs/PROMPTS.md](docs/PROMPTS.md) | The AI prompts used during development |
| [docs/uml/](docs/uml) | 12 UML diagrams (PlantUML source + PNG) |

## Setup

### Requirements
- Java 26 (the Gradle toolchain is set to 26)
- Python 3 on the `PATH` as `python3` (needed for code questions)
- Optional: [Ollama](https://ollama.com) for real LLMs. Without it, the mock model still works.

### Install the models (optional, about 3 GB)
```bash
ollama pull llama3.2:3b
ollama pull qwen2.5-coder:1.5b
```
On an 8 GB machine, let Ollama keep only one model in memory: `OLLAMA_MAX_LOADED_MODELS=1 ollama serve`.

### Run
```bash
./gradlew bootRun
```
Open http://localhost:8080. On first start, four sample datasets are loaded:
- Quick Check (5 questions)
- CS Fundamentals (20 short-answer and multiple-choice questions)
- Python Coding (8 problems with tests)
- Open-ended (LLM judge) (6 questions with reference answers)

Data is stored in `./data/evalstudio.mv.db`; delete that folder to start fresh.
The H2 console is at http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:./data/evalstudio`, user `sa`, no password).

To use another port: `./gradlew bootRun --args='--server.port=8081'`.

### Test
```bash
./gradlew test          # 122 tests, no Ollama needed
./gradlew ollamaTest    # 1 extra test that calls a real local Ollama
```

### Build a single deployable JAR
```bash
./gradlew bootJar
java -jar build/libs/demo-1.0.0.jar
```

## Quick demo (2 minutes)
1. **Datasets** → open *Python Coding* to see questions and their tests (filter by category or type).
2. **New evaluation** (top right) → dataset *Python Coding*, tick *Mock model*, *llama3.2:3b* and *qwen2.5-coder:1.5b* → **Start evaluation**.
3. Watch the live progress on the run page. When the run finishes, the results table and charts appear; the **Answers** tab lists every answer with filters and paging.
4. Click **Review** (or **Review queue** in the sidebar). The mock's `binary_search` answer timed out (an infinite loop). Mark it **Fail** with a note, then click **Undo last decision** to show the Command pattern.
5. Click **Compare models** to see where the models disagree, then download the **Report** or **CSV**.
6. **New evaluation** → *Open-ended (LLM judge)*, model *Mock model*, judge *Mock model* (or `llama3.2:3b`), rubric *Completeness* → **Start evaluation**. Open an answer to see the judge's score and reason. Run it again with *No judge*: every answer goes to review (Null Object).
7. **Runs** has search, status and dataset filters; **Models** shows which models are reachable and the leaderboard.
8. **Model arena** (sidebar, Insights): pick `llama3.2:3b` vs `mock`: who wins, by category, and the questions that decided it. **Swap** flips the sides.
9. **Playground** (sidebar, Evaluate): click the *LIFO* example, tick every model, **Ask models**: the answers appear side by side, scored against *Stack*, with *Best* and *Fastest* badges.
10. **New evaluation** with two or more models, tick **Run models in parallel** → the run finishes sooner and its page shows *Scheduling: Parallel*. In the **Playground**, *Ask at the same time* (on by default) shows the time you waited next to the time one model after another would take.

## Configuration (`src/main/resources/application.properties`)
| Property | Default | Meaning |
|---|---|---|
| `evalstudio.ollama.base-url` | `http://localhost:11434` | Ollama server |
| `evalstudio.ollama.models` | `llama3.2:3b,qwen2.5-coder:1.5b` | Models offered in the UI (installed models are added automatically) |
| `evalstudio.ollama.temperature` / `seed` | `0.0` / `42` | Repeatable answers |
| `evalstudio.ollama.retry-attempts` / `retry-backoff-millis` | `2` / `500` | RetryingProvider decorator |
| `evalstudio.verdict.pass-threshold` / `fail-threshold` | `0.8` / `0.4` | Score ≥ pass → PASS, < fail → FAIL, otherwise NEEDS_REVIEW |
| `evalstudio.python.timeout-seconds` | `5` | Kill code that runs longer than this |
| `evalstudio.judge.max-calls-per-run` | `200` | Most judge calls one run may make (JudgeProxy) |
| `evalstudio.parallel.max-models` | `3` | Most models that answer at the same time when parallel runs are on (`ModelRunner` thread pool) |

## Dataset format
CSV header: `id,category,type,prompt,expected_answer,choices,test_code`

- `type` is `SHORT_ANSWER`, `MULTIPLE_CHOICE`, `CODE_PYTHON` or `OPEN_ENDED`.
- Open-ended: `expected_answer` is the reference answer the judge compares with.
- Multiple choice: `choices` separated by `|`; `expected_answer` is a letter.
- Python: `test_code` holds `assert` lines. Use JSON or JSONL for code questions:

```json
{"id":"PY01","category":"basics","type":"CODE_PYTHON","prompt":"Write add(a, b).","test_code":"assert add(2, 3) == 5"}
```

## Git history (refactoring evidence)
| Tag | Meaning |
|---|---|
| `v1-generated` | The original AI-generated prototype |
| `v2-refactored` | Refactoring pass 1 on the prototype (R1–R8) |
| `v3-features` | Full feature build |
| `v4-refactored` | Refactoring pass 2 on the new code (P2-1 to P2-4) |
| `v5-judge` | LLM-as-judge with four more patterns; refactoring pass 3 (P3-1 to P3-5) |
| `v6-ui` | Product-grade web UI: sidebar layout, search, filters and paging, Models page (P3-6) |
| `v7-explore` | Model arena and Playground pages (P3-7) |
| `v8-parallel` | Run models in parallel, in runs and the Playground (P3-8) |
| `part1-final` | **Final submission** (same commit as the latest version) |

`git diff v1-generated v2-refactored` shows refactoring pass 1. `git diff v3-features v4-refactored` shows pass 2.
`git diff v4-refactored v5-judge` shows pass 3 and the judge feature. `git diff v5-judge v6-ui` shows the UI rebuild. `git diff v6-ui v7-explore` shows the arena and playground. `git diff v7-explore v8-parallel` shows parallel runs.

## Security note on code execution
Model-generated Python runs in a separate `python3 -I` process, in a new temporary folder, with a
reduced environment and a hard timeout. This is **process isolation for a local demo, not a
security sandbox**. A production system would run each submission in a locked-down container
(no network, read-only file system, CPU and memory limits).
