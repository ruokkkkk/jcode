package jcode.agent;

import jcode.AnsiColors;

import java.util.Collections;
import java.util.Map;

/**
 * Formats tool call information for terminal output.
 * Used by {@link ToolCallHook} for write operations (edit_file, write_file).
 * Read/search/execute operations are collapsed by the Hook itself.
 */
public final class ToolCallFormatter {

    private ToolCallFormatter() {}

    /**
     * Returns formatted output for a single tool call.
     * Uses embedded ANSI color codes for consistent terminal styling.
     */
    public static String format(String toolName, Map<String, Object> input) {
        if (input == null) {
            input = Collections.emptyMap();
        }

        switch (toolName) {
            case "edit_file" -> {
                String path = input.getOrDefault("path", "unknown").toString();
                String oldStr = input.getOrDefault("old_string", "").toString();
                String newStr = input.getOrDefault("new_string", "").toString();
                return formatEditFile(shortPath(path), oldStr, newStr);
            }
            case "write_file" -> {
                String path = input.getOrDefault("path", "unknown").toString();
                String content = input.getOrDefault("content", "").toString();
                return formatWriteFile(shortPath(path), content);
            }
            default -> {
                // Fallback for unknown tools
                String inputStr = formatInput(input);
                return "\n  " + AnsiColors.dim(toolName + "(" + inputStr + ")");
            }
        }
    }

    /** Format edit_file with diff preview */
    private static String formatEditFile(String path, String oldStr, String newStr) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("  ").append(AnsiColors.label("Editing ")).append(AnsiColors.value(path));

        String[] oldLines = oldStr.isEmpty() ? new String[0] : oldStr.split("\n", -1);
        String[] newLines = newStr.isEmpty() ? new String[0] : newStr.split("\n", -1);
        int maxLines = Math.max(oldLines.length, newLines.length);

        if (maxLines <= 15) {
            for (String line : oldLines) {
                sb.append("\n  ").append(AnsiColors.RED).append("- ").append(line).append(AnsiColors.RESET);
            }
            for (String line : newLines) {
                sb.append("\n  ").append(AnsiColors.GREEN).append("+ ").append(line).append(AnsiColors.RESET);
            }
        } else {
            for (int i = 0; i < 3 && i < oldLines.length; i++) {
                sb.append("\n  ").append(AnsiColors.RED).append("- ").append(oldLines[i]).append(AnsiColors.RESET);
            }
            if (oldLines.length > 3) {
                sb.append("\n  ").append(AnsiColors.dim("  ... (" + (oldLines.length - 3) + " more lines)"));
            }
            for (int i = 0; i < 3 && i < newLines.length; i++) {
                sb.append("\n  ").append(AnsiColors.GREEN).append("+ ").append(newLines[i]).append(AnsiColors.RESET);
            }
            if (newLines.length > 3) {
                sb.append("\n  ").append(AnsiColors.dim("  ... (" + (newLines.length - 3) + " more lines)"));
            }
        }

        sb.append("\n").append(AnsiColors.dim(String.format("  %d line%s removed, %d added",
            oldLines.length, oldLines.length == 1 ? "" : "s", newLines.length)));
        return sb.toString();
    }

    /** Format write_file with line count */
    private static String formatWriteFile(String path, String content) {
        int lines = content.isEmpty() ? 0 : content.split("\n", -1).length;
        return "\n  " + AnsiColors.label("Creating ") + AnsiColors.value(path)
            + AnsiColors.dim(" (" + lines + " lines)");
    }

    /** Shorten paths by stripping working directory prefix */
    static String shortPath(String path) {
        String cwd = System.getProperty("user.dir", "");
        if (path.startsWith(cwd + "\\") || path.startsWith(cwd + "/")) {
            return path.substring(cwd.length() + 1);
        }
        String normalizedCwd = cwd.replace("\\", "/");
        String normalizedPath = path.replace("\\", "/");
        if (normalizedPath.startsWith(normalizedCwd + "/")) {
            return normalizedPath.substring(normalizedCwd.length() + 1);
        }
        return path;
    }

    /** Format input map as a compact string for fallback output */
    private static String formatInput(Map<String, Object> input) {
        if (input.isEmpty()) return "";
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.writeValueAsString(input);
        } catch (Exception e) {
            return input.toString();
        }
    }
}
