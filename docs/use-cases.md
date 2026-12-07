# EvalStudio: Use Cases

Actors: **Engineer** (primary user), **Reviewer** (a specialised Engineer), **Ollama** and **Python** (external systems).
Diagram: [uml/01-use-case.png](uml/01-use-case.png)

## UC1 Upload dataset
- **Actor:** Engineer
- **Precondition:** has a CSV, JSON or JSONL file
- **Main flow:**
  1. The Engineer opens Datasets, chooses a file and optionally a name, and clicks Upload.
  2. The system picks a parser from the file extension and reads the rows.
  3. The system runs the validation chain: size, then required fields, then duplicate IDs, then type rules.
  4. The system saves the dataset and its questions, logs an activity entry, and shows the dataset page.
- **Alternatives:**
  - 2a. Unsupported extension: show an error.
  - 3a. Any problem is found: show every problem with its line number. Nothing is saved.

## UC2 Browse dataset
The Engineer opens a dataset and filters its questions by category and type. Multiple-choice
options and Python tests are shown.

## UC3 Configure and start a run
- **Actor:** Engineer
- **Main flow:**
  1. The Engineer opens New run, picks a dataset and one or more available models, and
     optionally a sample size, a name and the cache option.
  2. The system builds a `RunRequest`, which is validated by its Builder.
  3. The system checks that every model is available.
  4. The system saves the run as QUEUED and hands it to the background executor.
  5. The system redirects to the run page.
- **Alternatives:**
  - 2a. No model is selected: show an error.
  - 3a. Ollama is down or a model is not installed: show "not available" and the `ollama pull` command.
  - 3b. Unknown provider name: show "Unsupported model provider".

## UC4 Monitor or cancel a run
The run page polls progress every 1.5 seconds and reloads when the run finishes. The Engineer
can click Cancel; the run stops after the current question and is marked CANCELLED.

## UC5 Analyze results
The Engineer sees a summary per model (pass rate, passed, failed, needs review, errors, average
score, average latency), three charts, and every answer. Answers can be filtered by model,
verdict and category. Clicking an answer shows the full response, the scores, the code
execution output and the review history.

## UC6 Compare models
The compare page ranks models for the run, shows pass rate by category, and lists every
question where models received different final verdicts.

## UC7 Review flagged answers (with undo)
- **Actor:** Reviewer
- **Precondition:** answers with verdict NEEDS_REVIEW exist (borderline score, timeout, no
  option letter found, or a model error)
- **Main flow:**
  1. The Reviewer opens Review, optionally filtered by run.
  2. For each answer, the Reviewer compares the expected and actual answers and the execution output.
  3. The Reviewer clicks PASS or FAIL and optionally adds a note.
  4. The system executes a review command, stores an audit record, updates the final verdict and logs an activity entry.
  5. Pass rates and charts now use the human verdict.
- **Alternative:** 4a. The Reviewer clicks Undo. The last command is undone, the previous
  verdict is restored, and the audit record is marked "undone".

## UC8 Export report
From a run, the Engineer downloads either a CSV file with one row per answer, including final
verdicts and reviewer notes, or a Markdown report with summary tables and every failed or
flagged answer.

## UC9 Check model status
The dashboard and the New run page show each model as Available or Unavailable, with the reason
(Ollama not running, or the model not installed).

## UC10 Grade open-ended answers with an LLM judge
- **Actor:** ML Engineer
- **Precondition:** a dataset with OPEN_ENDED questions (each with a reference answer), for
  example the bundled "Open-ended (LLM judge)" sample.
- **Main flow:**
  1. On New run, the Engineer picks the dataset and the models to test.
  2. In the *LLM-as-judge* section they pick a judge model (for example `llama3.2:3b`, or the mock
     model offline), a rubric (Correctness, Completeness, Clarity) and optionally an extra
     instruction such as "Be strict about technical terms".
  3. The system copies the rubric preset, adds the instruction to the copy, and starts the run.
  4. For each open-ended answer the judge returns a score from 1 to 5 and a reason. The score
     becomes the answer's overall score (5 = 1.0, 3 = 0.5, 1 = 0.0); the verdict policy turns it
     into PASS, FAIL or NEEDS_REVIEW.
  5. The answer page shows "Judge's verdict" with the judge, score and reason; exports include it.
- **Alternatives:**
  - 2a. No judge chosen: every open-ended answer is marked NEEDS_REVIEW for a human (Null Object).
  - 4a. The judge's reply has no readable score, or the judge model fails: that answer is NEEDS_REVIEW with the reason.
  - 4b. The run reaches the judge call budget: remaining open-ended answers are NEEDS_REVIEW.

## UC12 Put two models head to head (Model arena)
- **Actor:** ML Engineer
- **Main flow:** the Engineer opens *Model arena* and picks two models (and optionally one run).
  For every question both models answered, the latest answer of each is compared: a model wins the
  question when its final verdict is PASS and the other's is not. The page shows the wins, the ties,
  a win bar per category, and the deciding questions with both answers, each linking to its answer page.
- **Alternative flows:**
  - fewer than two models have completed runs: the page explains that two are needed;
  - the two models share no question: the page says so;
  - the same model is picked twice: "Pick two different models."

## UC13 Try a prompt on several models (Playground)
- **Actor:** ML Engineer
- **Main flow:** the Engineer types a prompt (or clicks an example), optionally an expected answer,
  ticks one to six models and clicks *Ask models*. Each model answers in turn; the answers appear
  side by side with their latency. With an expected answer each one is scored like a short-answer
  question and gets a verdict; the best score and the fastest answer are badged. Nothing is saved.
- **Alternative flows:**
  - empty or too long prompt, no model or more than six: an error is shown and nothing is sent;
  - a model is not running or fails: its card shows the error and the other models still answer.
  - *Ask at the same time* is ticked (the default): the models answer in parallel (UC14) and the page
    shows the time waited next to the time one after another would have taken.

## UC14 Run models in parallel
- **Actor:** ML Engineer
- **Main flow:** on *New evaluation* the Engineer picks two or more models, ticks *Run models in
  parallel* and starts the run. Up to `evalstudio.parallel.max-models` models answer the questions at
  the same time, each in its own thread; progress counts every answer; when all models are done the run
  completes. The run page shows *Scheduling: Parallel*.
- **Alternative flows:**
  - only one model is picked: the option has no effect and the run is recorded as sequential;
  - one model fails on a question: that answer is recorded as an error and the others continue (as in UC3);
  - the run is cancelled: every model stops at its next question (UC11).

## UC11 Cancel a run
- **Actor:** ML Engineer
- **Main flow:** the Engineer clicks *Cancel run*. What happens depends on the run's state (State pattern):
  - QUEUED: the run is cancelled immediately and will never start.
  - RUNNING: the current model call finishes, then the run stops as CANCELLED.
  - COMPLETED, FAILED or CANCELLED: nothing to cancel; the page says so.

