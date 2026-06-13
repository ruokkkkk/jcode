package jcode.ui;

/**
 * Lightweight Markdown-to-ANSI renderer for terminal output.
 * Converts Markdown syntax to ANSI color/style codes suitable for CLI display.
 *
 * Supports: bold, italic, strikethrough, inline code, code blocks,
 * tables, lists, headers, blockquotes, links, horizontal rules.
 */
public final class MarkdownCliRenderer {

    // ANSI codes
    private static final String BOLD = "\033[1m";
    private static final String ITALIC = "\033[3m";
    private static final String STRIKETHROUGH = "\033[9m";
    private static final String DIM = "\033[2m";
    private static final String YELLOW = "\033[93m";
    private static final String GRAY = "\033[90m";
    private static final String RESET = "\033[0m";
    private static final String SEPARATOR = "-".repeat(60);

    private MarkdownCliRenderer() {}

    /** Render a complete Markdown string to ANSI-colored terminal output. */
    public static String render(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return markdown;
        }

        String[] lines = markdown.split("\n", -1);
        StringBuilder out = new StringBuilder();
        int i = 0;

        while (i < lines.length) {
            String line = lines[i];

            // Code block (fenced)
            if (line.trim().startsWith("```")) {
                out.append(renderCodeBlock(lines, i));
                i = skipToEndOfCodeBlock(lines, i);
                continue;
            }

            // Horizontal rule (must check before header since # can overlap with --- in edge cases)
            if (isHorizontalRule(line)) {
                out.append(DIM).append(SEPARATOR).append(RESET).append("\n");
                i++;
                continue;
            }

            // Header
            if (line.trim().startsWith("#")) {
                out.append(renderHeader(line.trim()));
                i++;
                while (i < lines.length && lines[i].trim().isEmpty()) i++;
                continue;
            }

            // Blockquote
            if (line.startsWith("> ") || line.startsWith(">")) {
                out.append(renderBlockquote(lines, i));
                while (i < lines.length && (lines[i].startsWith("> ") || lines[i].startsWith(">"))) i++;
                continue;
            }

            // Table detection
            if (i + 1 < lines.length && isTableRow(line) && isTableRow(lines[i + 1]) && isTableSeparator(lines[i + 1])) {
                out.append(renderTable(lines, i));
                i = skipTableRows(lines, i);
                while (i < lines.length && lines[i].trim().isEmpty()) i++;
                continue;
            }

            // Unordered list
            if (isUnorderedListItem(line)) {
                out.append(renderUnorderedList(lines, i));
                while (i < lines.length && isUnorderedListItem(lines[i])) i++;
                continue;
            }

            // Ordered list
            if (isOrderedListItem(line)) {
                out.append(renderOrderedList(lines, i));
                while (i < lines.length && isOrderedListItem(lines[i])) i++;
                continue;
            }

            // Regular text
            out.append(renderInline(line)).append("\n");
            i++;
        }

        // Strip trailing newline
        if (out.length() > 0 && out.charAt(out.length() - 1) == '\n') {
            out.setLength(out.length() - 1);
        }
        return out.toString();
    }

    // --- Block-level rendering ---

    private static int skipToEndOfCodeBlock(String[] lines, int start) {
        for (int i = start + 1; i < lines.length; i++) {
            if (lines[i].trim().startsWith("```")) return i + 1;
        }
        return lines.length;
    }

    private static String renderCodeBlock(String[] lines, int start) {
        StringBuilder sb = new StringBuilder();
        String langLine = lines[start].trim();
        String lang = langLine.length() > 3 ? langLine.substring(3).trim() : "";
        sb.append("\n").append(DIM).append("+-- ").append(lang.isEmpty() ? "code" : lang).append(" --").append("-".repeat(50)).append("-+").append(RESET).append("\n");

        for (int i = start + 1; i < lines.length; i++) {
            if (lines[i].trim().startsWith("```")) break;
            sb.append(DIM).append("|  ").append(lines[i]).append(RESET).append("\n");
        }
        sb.append(DIM).append("+").append("-".repeat(64)).append("-+").append(RESET).append("\n");
        return sb.toString();
    }

    private static String renderHeader(String line) {
        int hashCount = 0;
        while (hashCount < line.length() && line.charAt(hashCount) == '#') hashCount++;
        hashCount = Math.min(hashCount, 3);

        String text = line.substring(hashCount).trim();
        String prefix = switch (hashCount) {
            case 1 -> "## ";
            case 2 -> "## ";
            default -> "## ";
        };
        return "\n" + BOLD + prefix + text + RESET + "\n";
    }

    private static String renderBlockquote(String[] lines, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.length && (lines[i].startsWith("> ") || lines[i].startsWith(">")); i++) {
            String content = lines[i].startsWith("> ") ? lines[i].substring(2) : lines[i].substring(1);
            sb.append(DIM).append("> ").append(content).append(RESET).append("\n");
        }
        return sb.toString();
    }

    private static int skipTableRows(String[] lines, int start) {
        for (int i = start; i < lines.length; i++) {
            if (!isTableRow(lines[i])) return i;
            if (isTableSeparator(lines[i])) return i + 1; // skip past separator too
        }
        return lines.length;
    }

    private static String renderTable(String[] lines, int start) {
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        // First line is the header
        rows.add(parseTableRow(lines[start]));
        // Find and skip the separator line, then collect data rows
        int i = start + 1;
        while (i < lines.length && !isTableSeparator(lines[i])) i++;
        if (i < lines.length) i++; // skip past separator
        for (; i < lines.length; i++) {
            if (!isTableRow(lines[i])) break;
            rows.add(parseTableRow(lines[i]));
        }

        if (rows.isEmpty()) return "";

        // Calculate column count and widths
        int maxCols = 0;
        for (String[] row : rows) maxCols = Math.max(maxCols, row.length);

        int[] widths = new int[Math.max(maxCols, 1)];
        for (String[] row : rows) {
            for (int j = 0; j < row.length && j < maxCols; j++) {
                widths[j] = Math.max(widths[j], row[j].length());
            }
        }
        for (int j = 0; j < widths.length; j++) widths[j] = Math.max(widths[j], 3);

        StringBuilder sb = new StringBuilder();

        // Separator line builder
        StringBuilder sepBuilder = new StringBuilder();
        for (int j = 0; j < widths.length; j++) {
            if (j > 0) sepBuilder.append("|");
            sepBuilder.append("-".repeat(Math.max(3, widths[j] + 2)));
        }
        String sep = sepBuilder.toString();

        // Header (bold)
        sb.append(BOLD).append("| ");
        for (int j = 0; j < widths.length; j++) {
            if (j > 0) sb.append(" | ");
            sb.append(j < rows.get(0).length ? padRight(rows.get(0)[j], widths[j]) : "");
        }
        sb.append(" |").append(RESET).append("\n");
        sb.append(DIM).append(sep).append(RESET).append("\n");

        // Data rows (dim)
        for (int r = 1; r < rows.size(); r++) {
            sb.append(DIM).append("| ");
            for (int j = 0; j < widths.length; j++) {
                if (j > 0) sb.append(" | ");
                sb.append(j < rows.get(r).length ? padRight(rows.get(r)[j], widths[j]) : "");
            }
            sb.append(" |").append(RESET).append("\n");
        }
        sb.append(DIM).append("|").append(sep.substring(1)).append(RESET).append("\n");

        return "\n" + sb.toString();
    }

    private static String renderUnorderedList(String[] lines, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.length && isUnorderedListItem(lines[i]); i++) {
            String content = lines[i].trim();
            if (content.startsWith("- ")) content = content.substring(2).trim();
            else if (content.startsWith("* ")) content = content.substring(2).trim();
            sb.append("  - ").append(renderInline(content)).append("\n");
        }
        return sb.toString();
    }

    private static String renderOrderedList(String[] lines, int start) {
        StringBuilder sb = new StringBuilder();
        int num = 1;
        for (int i = start; i < lines.length && isOrderedListItem(lines[i]); i++) {
            String line = lines[i].trim();
            int dotIdx = line.indexOf('.');
            String content = dotIdx >= 0 && dotIdx + 1 < line.length() ? line.substring(dotIdx + 1).trim() : line;
            sb.append("  ").append(num++).append(". ").append(renderInline(content)).append("\n");
        }
        return sb.toString();
    }

    // --- Inline rendering ---

    private static String renderInline(String text) {
        if (text == null || text.trim().isEmpty()) return text;

        StringBuilder out = new StringBuilder();
        int i = 0;
        char[] chars = text.toCharArray();

        while (i < chars.length) {
            // Inline code: `code` (but not ``)
            if (i < chars.length - 1 && chars[i] == '`' && chars[i + 1] != '`') {
                i++;
                int end = text.indexOf('`', i);
                if (end > i) {
                    out.append(YELLOW).append(new String(chars, i, end - i)).append(RESET);
                    i = end + 1;
                    continue;
                }
            }

            // Strikethrough: ~~text~~
            if (i < chars.length - 2 && chars[i] == '~' && chars[i + 1] == '~') {
                i += 2;
                int end = findClosing(chars, i, "~~");
                if (end > i) {
                    out.append(STRIKETHROUGH).append(new String(chars, i, end - i)).append(RESET);
                    i = end + 2;
                    continue;
                }
            }

            // Bold: **text** or __text__
            if (i < chars.length - 1 && ((chars[i] == '*' && chars[i + 1] == '*') ||
                                         (chars[i] == '_' && chars[i + 1] == '_'))) {
                i += 2;
                int end = findClosing(chars, i, String.valueOf(chars[i - 2]));
                if (end > i) {
                    out.append(BOLD).append(new String(chars, i, end - i)).append(RESET);
                    i = end + 2;
                    continue;
                }
            }

            // Italic: *text* or _text_ (single marker)
            if (i < chars.length && (chars[i] == '*' || chars[i] == '_')) {
                char marker = chars[i];
                // Skip if part of bold (already handled above)
                if (i + 1 < chars.length && chars[i + 1] == marker) {
                    out.append(escapeAnsi(String.valueOf(chars[i])));
                    i++;
                    continue;
                }
                int end = findClosingSingle(chars, i + 1, marker);
                if (end > i + 1) {
                    out.append(ITALIC).append(new String(chars, i + 1, end - i - 1)).append(RESET);
                    i = end + 1;
                    continue;
                }
            }

            // Link: [text](url)
            if (i < chars.length - 1 && chars[i] == '[') {
                int closeBracket = text.indexOf(']', i + 1);
                if (closeBracket > i + 1 && closeBracket + 1 < chars.length && chars[closeBracket + 1] == '(') {
                    int closeParen = text.indexOf(')', closeBracket + 2);
                    if (closeParen > closeBracket + 1) {
                        out.append(BOLD).append(new String(chars, i + 1, closeBracket - i - 1)).append(RESET);
                        i = closeParen + 1;
                        continue;
                    }
                }
            }

            out.append(escapeAnsi(String.valueOf(chars[i])));
            i++;
        }

        return out.toString();
    }

    /** Find closing double-marker (like ** or ~~) */
    private static int findClosing(char[] chars, int start, String marker) {
        for (int j = start; j < chars.length; j++) {
            String sub = j + marker.length() <= chars.length ?
                new String(chars, j, marker.length()) : "";
            if (sub.equals(marker)) return j;
        }
        return -1;
    }

    /** Find single closing marker that isn't doubled */
    private static int findClosingSingle(char[] chars, int start, char marker) {
        for (int j = start; j < chars.length; j++) {
            if (chars[j] == marker && (j + 1 >= chars.length || chars[j + 1] != marker)) {
                return j;
            }
        }
        return -1;
    }

    // --- Helpers ---

    private static boolean isHorizontalRule(String line) {
        String trimmed = line.trim();
        if (trimmed.length() < 3) return false;
        char c = trimmed.charAt(0);
        if (c != '-' && c != '*' && c != '_') return false;
        return trimmed.replaceAll("[\\s" + c + "]", "").isEmpty();
    }

    private static boolean isTableRow(String line) {
        String trimmed = line.trim();
        return trimmed.startsWith("|") && trimmed.endsWith("|") && trimmed.indexOf('|', 1) > 0;
    }

    private static boolean isTableSeparator(String line) {
        String trimmed = line.trim();
        if (!trimmed.startsWith("|") || !trimmed.endsWith("|")) return false;
        String[] parts = trimmed.split("\\|");
        for (String part : parts) {
            String s = part.trim();
            if (s.isEmpty()) continue;
            if (!s.matches("^[-:]+$")) return false;
        }
        return true;
    }

    private static boolean isUnorderedListItem(String line) {
        String trimmed = line.trim();
        return (trimmed.startsWith("- ") || trimmed.startsWith("* ")) && trimmed.length() > 2;
    }

    private static boolean isOrderedListItem(String line) {
        String trimmed = line.trim();
        int dotIdx = trimmed.indexOf('.');
        if (dotIdx <= 0 || dotIdx >= 2) return false;
        for (int i = 0; i < dotIdx; i++) {
            if (!Character.isDigit(trimmed.charAt(i))) return false;
        }
        return trimmed.length() > dotIdx + 1 && trimmed.charAt(dotIdx + 1) == ' ';
    }

    private static String[] parseTableRow(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("|")) trimmed = trimmed.substring(1);
        if (trimmed.endsWith("|")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        String[] parts = trimmed.split("\\|");
        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].trim();
        }
        return parts;
    }

    private static String padRight(String s, int width) {
        if (s.length() >= width) return s;
        return s + " ".repeat(width - s.length());
    }

    private static String escapeAnsi(String s) {
        return s.replace("\033", "")
                .replace("", "")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
