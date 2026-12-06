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
