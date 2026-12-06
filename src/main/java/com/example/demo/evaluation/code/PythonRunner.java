package com.example.demo.evaluation.code;

import com.example.demo.shared.EvalStudioProperties;
import com.example.demo.shared.Text;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Runs Python source in a separate process, in a new temporary folder, with isolated mode
 * (python -I), a minimal environment and a hard timeout.
 *
 * This is process isolation for a local demo, NOT a security sandbox: the code can still
 * use the file system and network. A production system would run each submission in a
 * locked-down container (no network, read-only file system, CPU and memory limits).
 */
@Component
public class PythonRunner {

    private final String command;
    private final int timeoutSeconds;
    private final int maxOutputChars;

    public PythonRunner(EvalStudioProperties properties) {
        this.command = properties.python().command();
        this.timeoutSeconds = properties.python().timeoutSeconds();
        this.maxOutputChars = properties.python().maxOutputChars();
    }

    public int timeoutSeconds() {
        return timeoutSeconds;
    }

    public ExecutionResult run(String source) {
        long start = System.nanoTime();
        Path dir = null;
        try {
            dir = Files.createTempDirectory("evalstudio-py-");
            Path script = dir.resolve("solution.py");
            Path output = dir.resolve("output.txt");
            Files.writeString(script, source, StandardCharsets.UTF_8);

            ProcessBuilder builder = new ProcessBuilder(command, "-I", script.getFileName().toString())
                .directory(dir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
            Map<String, String> env = builder.environment();
            String path = env.getOrDefault("PATH", "/usr/bin:/bin");
            env.clear();
            env.put("PATH", path + ":/opt/homebrew/bin:/usr/local/bin");
            env.put("PYTHONDONTWRITEBYTECODE", "1");

            Process process = builder.start();
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            long duration = (System.nanoTime() - start) / 1_000_000;

            if (!finished) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                process.waitFor(2, TimeUnit.SECONDS);
                return new ExecutionResult(ExecutionResult.Status.TIMEOUT, -1,
                    "Timed out after " + timeoutSeconds + " s (possible infinite loop)\n" + read(output), duration);
            }

            int exit = process.exitValue();
            return new ExecutionResult(exit == 0 ? ExecutionResult.Status.PASSED : ExecutionResult.Status.FAILED,
                exit, read(output), duration);
        } catch (IOException e) {
            return new ExecutionResult(ExecutionResult.Status.ERROR, -1,
                "Could not run '" + command + "': " + e.getMessage(), (System.nanoTime() - start) / 1_000_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ExecutionResult(ExecutionResult.Status.ERROR, -1, "Interrupted", 0);
        } finally {
            deleteQuietly(dir);
        }
    }

    private String read(Path output) throws IOException {
        if (!Files.exists(output)) return "";
        byte[] bytes = Files.readAllBytes(output);
        return Text.truncate(new String(bytes, StandardCharsets.UTF_8).strip(), maxOutputChars);
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // temp folder; the OS cleans it eventually
        }
    }
}
