package jcode;

/**
 * ANSI color utility for terminal output styling.
 * Provides semantic color methods for consistent look across the CLI.
 */
public final class AnsiColors {

    // Reset
    public static final String RESET = "\033[0m";

    // Regular colors
    public static final String BLACK   = "\033[30m";
    public static final String RED     = "\033[31m";
    public static final String GREEN   = "\033[32m";
    public static final String YELLOW  = "\033[33m";
    public static final String BLUE    = "\033[34m";
    public static final String MAGENTA = "\033[35m";
    public static final String CYAN    = "\033[36m";
    public static final String WHITE   = "\033[37m";

    // Bold / bright
    public static final String BOLD       = "\033[1m";
    public static final String DIM        = "\033[2m";
    public static final String BOLD_CYAN  = "\033[1;36m";
    public static final String BOLD_GREEN = "\033[1;32m";
    public static final String BOLD_RED   = "\033[1;31m";

    // Bright colors
    public static final String BRIGHT_BLACK  = "\033[90m";
    public static final String BRIGHT_CYAN   = "\033[96m";
    public static final String BRIGHT_GREEN  = "\033[92m";
    public static final String BRIGHT_YELLOW = "\033[93m";

    private AnsiColors() {}

    // --- Semantic helpers ---

    /** Format a banner / header line */
    public static String banner(String text) {
        return BOLD_CYAN + text + RESET;
    }

    /** Format an info label (e.g., "Session:", "Model:") */
    public static String label(String text) {
        return CYAN + text + RESET;
    }

    /** Format a value next to a label */
    public static String value(String text) {
        return WHITE + text + RESET;
    }

    /** Format a success message */
    public static String success(String text) {
        return BOLD_GREEN + text + RESET;
    }

    /** Format an error message */
    public static String error(String text) {
        return BOLD_RED + text + RESET;
    }

    /** Format a warning / hint */
    public static String warn(String text) {
        return YELLOW + text + RESET;
    }

    /** Format a dim / secondary text (timestamps, durations) */
    public static String dim(String text) {
        return BRIGHT_BLACK + text + RESET;
    }

    /** Format a command name in help text */
    public static String command(String text) {
        return BRIGHT_CYAN + text + RESET;
    }

    /** Format the REPL prompt string */
    public static String prompt(String text) {
        return BOLD_CYAN + text + RESET;
    }
}
