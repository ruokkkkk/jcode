package jcode.filesystem;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Cross-platform path normalizer.
 * <p>
 * AgentScope tools receive paths in various formats from the LLM.
 * This class normalizes them all to workspace-relative POSIX-style paths
 * that work consistently on Windows, Linux, and macOS.
 * <p>
 * Conversion rules:
 * <ul>
 *   <li>Backslashes → forward slashes</li>
 *   <li>Windows drive letters (C:) stripped</li>
 *   <li>Absolute paths made relative to workspace</li>
 *   <li>Redundant segments (./, ../) resolved</li>
 * </ul>
 */
public final class PathNormalizer {

    private final Path workspaceRoot;
    private final boolean isWindows;

    public PathNormalizer(Path workspaceRoot) {
        this.workspaceRoot = workspaceRoot.toAbsolutePath().normalize();
        this.isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /**
     * Normalize a path string from the LLM to a workspace-relative path.
     *
     * @param input raw path from LLM (e.g. "C:\project\src\Foo.java", "/workspace/src/Foo.java", "src/Foo.java")
     * @return normalized workspace-relative path (e.g. "src/Foo.java")
     */
    public String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        String path = input.trim();

        // Step 1: Backslashes → forward slashes
        path = path.replace('\\', '/');

        // Step 2: Strip Windows drive letter (C:, D:, etc.)
        if (isWindows && path.length() >= 2 && path.charAt(1) == ':') {
            path = path.substring(2);
        }

        // Step 3: Strip leading slash to make it relative
        while (path.startsWith("/")) {
            path = path.substring(1);
        }

        // Step 4: Try to resolve against workspace if it looks absolute
        // (e.g. "D:/ideaprojects/jcode/src/Foo.java" → "src/Foo.java")
        if (isWindows) {
            String workspaceStr = workspaceRoot.toString().replace('\\', '/');
            // Strip drive letter from workspace path too
            if (workspaceStr.length() >= 2 && workspaceStr.charAt(1) == ':') {
                workspaceStr = workspaceStr.substring(2);
            }
            workspaceStr = workspaceStr.startsWith("/") ? workspaceStr.substring(1) : workspaceStr;

            if (path.startsWith(workspaceStr)) {
                path = path.substring(workspaceStr.length());
                while (path.startsWith("/")) {
                    path = path.substring(1);
                }
            }
        } else {
            String workspaceStr = workspaceRoot.toString();
            if (path.startsWith(workspaceStr)) {
                path = path.substring(workspaceStr.length());
                while (path.startsWith("/")) {
                    path = path.substring(1);
                }
            }
        }

        // Step 5: Resolve . and .. segments
        Path resolved = Paths.get(path).normalize();
        path = resolved.toString().replace('\\', '/');

        // Step 6: Strip leading slash again after normalization
        while (path.startsWith("/")) {
            path = path.substring(1);
        }

        return path;
    }

    /**
     * Resolve a normalized workspace-relative path to an absolute Path.
     */
    public Path resolve(String normalizedPath) {
        if (normalizedPath == null || normalizedPath.isBlank()) {
            return workspaceRoot;
        }
        return workspaceRoot.resolve(normalizedPath).normalize();
    }

    /**
     * Check if a path is within the workspace (no path traversal).
     */
    public boolean isWithinWorkspace(String normalizedPath) {
        if (normalizedPath == null || normalizedPath.isBlank()) {
            return true;
        }
        Path resolved = resolve(normalizedPath);
        return resolved.startsWith(workspaceRoot);
    }

    public Path getWorkspaceRoot() {
        return workspaceRoot;
    }
}
