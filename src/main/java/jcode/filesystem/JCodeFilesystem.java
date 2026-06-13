package jcode.filesystem;

import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.harness.agent.filesystem.local.LocalFilesystemWithShell;
import io.agentscope.harness.agent.filesystem.model.ExecuteResponse;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Cross-platform filesystem for jcode.
 * <p>
 * Wraps AgentScope's LocalFilesystemWithShell and adds:
 * <ul>
 *   <li>Path normalization — converts Windows paths to workspace-relative POSIX paths</li>
 *   <li>Shell adaptation — Windows uses cmd.exe /c, Linux/macOS uses /bin/sh -c</li>
 *   <li>Workspace isolation — rejects paths that escape the workspace root</li>
 * </ul>
 */
public class JCodeFilesystem extends LocalFilesystemWithShell {

    private final PathNormalizer pathNormalizer;
    private final Path workspaceRoot;
    private final boolean isWindows;

    public JCodeFilesystem(Path workspaceRoot) {
        super(workspaceRoot.toAbsolutePath().normalize());
        this.workspaceRoot = workspaceRoot.toAbsolutePath().normalize();
        this.pathNormalizer = new PathNormalizer(this.workspaceRoot);
        this.isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /**
     * Normalize a path from the LLM to a workspace-safe path.
     */
    public String normalizePath(String input) {
        return pathNormalizer.normalize(input);
    }

    public boolean isWindows() {
        return isWindows;
    }

    /**
     * Execute a shell command with cross-platform support.
     * <p>
     * On Windows: uses cmd.exe /c to execute commands natively.
     * On Linux/macOS: uses /bin/sh -c (inherited behavior).
     * <p>
     * This solves the problem where AgentScope's default execute() calls sh -c,
     * which fails on Windows without Git Bash installed.
     */
    @Override
    public ExecuteResponse execute(RuntimeContext ctx, String command, Integer timeoutSeconds) {
        if (command == null || command.isBlank()) {
            return new ExecuteResponse("Empty command", 1, false);
        }

        try {
            ProcessBuilder pb = buildProcess(command);
            pb.redirectErrorStream(false);

            Process process = pb.start();

            // Read stdout and stderr concurrently to avoid deadlock
            StringBuilder stdout = new StringBuilder();
            StringBuilder stderr = new StringBuilder();

            Thread stdoutReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stdout.append(line).append(System.lineSeparator());
                    }
                } catch (IOException ignored) {
                }
            });

            Thread stderrReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stderr.append(line).append(System.lineSeparator());
                    }
                } catch (IOException ignored) {
                }
            });

            stdoutReader.start();
            stderrReader.start();

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
                stdoutReader.join(2000);
                stderrReader.join(2000);
                return new ExecuteResponse(
                        "Command timed out after " + timeoutSeconds + " seconds", 124, false);
            }

            stdoutReader.join(5000);
            stderrReader.join(5000);

            int exitCode = process.exitValue();
            String out = stdout.toString().trim();
            String err = stderr.toString().trim();
            String output = out + (err.isEmpty() ? "" : "\n[stderr] " + err);

            return new ExecuteResponse(output, exitCode, false);

        } catch (IOException e) {
            return new ExecuteResponse("IOException: " + e.getMessage(), 1, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ExecuteResponse("Interrupted: " + e.getMessage(), 1, false);
        }
    }

    /**
     * Get the current working directory (workspace root).
     */
    private Path getWorkingDirectory() {
        return pathNormalizer.getWorkspaceRoot();
    }

    /**
     * Build a ProcessBuilder with the appropriate shell for the current platform.
     */
    private ProcessBuilder buildProcess(String command) {
        ProcessBuilder pb;

        if (isWindows) {
            // Windows: use cmd.exe /c
            // Handle working directory via ProcessBuilder.directory()
            pb = new ProcessBuilder("cmd.exe", "/c", command);
        } else {
            // Linux/macOS: use /bin/sh -c
            pb = new ProcessBuilder("/bin/sh", "-c", command);
        }

        // Inherit environment variables
        pb.environment().putAll(System.getenv());

        // Set working directory
        Path workingDir = getWorkingDirectory();
        if (workingDir != null) {
            pb.directory(new File(workingDir.toString()));
        }

        return pb;
    }
}
