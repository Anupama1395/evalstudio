package com.example.demo.evaluation.code;

import com.example.demo.shared.EvalStudioProperties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PythonRunnerTest {

    private final PythonRunner runner = new PythonRunner(
        new EvalStudioProperties(null, null, new EvalStudioProperties.Python("python3", 1, 4000), null, null, null));

    @Test
    void passingProgram() {
        ExecutionResult r = runner.run("assert 1 + 1 == 2\nprint('ok')");
        assertEquals(ExecutionResult.Status.PASSED, r.status());
        assertTrue(r.output().contains("ok"));
    }

    @Test
    void failingAssertReportsTheError() {
        ExecutionResult r = runner.run("assert 1 + 1 == 3");
        assertEquals(ExecutionResult.Status.FAILED, r.status());
        assertTrue(r.output().contains("AssertionError"));
    }

    @Test
    void syntaxErrorFails() {
        assertEquals(ExecutionResult.Status.FAILED, runner.run("def broken(:\n  pass").status());
    }

    @Test
    void infiniteLoopTimesOut() {
        ExecutionResult r = runner.run("while True:\n    pass");
        assertEquals(ExecutionResult.Status.TIMEOUT, r.status());
        assertTrue(r.durationMs() < 5000);
    }
}
