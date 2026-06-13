package jcode.ui;

import jcode.AnsiColors;
import jcode.JCodeConfig;
import jcode.command.CommandHandler;
import jcode.command.CommandRegistry;
import jcode.ui.MarkdownCliRenderer;
import jcode.session.SessionTranscriptEntry;
import jcode.session.WorkspaceSession;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class CliRenderer {

    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SESSION_TIME_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    public String prompt() {
        return AnsiColors.prompt("jcode> ") + AnsiColors.RESET;
    }

    public void printWelcome(String version, String sessionId, JCodeConfig config) {
        System.out.println();
        System.out.println(AnsiColors.banner("jcode v" + version) + AnsiColors.dim("  Java coding assistant"));
        System.out.println(AnsiColors.label("Session: ") + AnsiColors.value(sessionId)
            + AnsiColors.dim("  |  ")
            + AnsiColors.label("Model: ") + AnsiColors.value(config.getModelName()));
        System.out.println(AnsiColors.label("Time:    ")
            + AnsiColors.dim(LocalDateTime.now().format(CLOCK_FORMAT)));
        System.out.println(AnsiColors.dim("Type /help for commands. Type your request directly to chat."));
        System.out.println();
    }

    public void printThinking() {
        System.out.println(AnsiColors.dim("thinking..."));
        System.out.println();
    }

    public void beginStreamingResponse() {
        // Intentionally no prefix line; stream content directly for a cleaner REPL feel.
    }

    public void appendAssistantChunk(String chunk) {
        System.out.print(chunk);
        System.out.flush();
    }

    public void finishStreamingResponse(long durationMs, String sessionId) {
        System.out.println();
        System.out.println();
        System.out.println(AnsiColors.dim("[session " + sessionId + " | completed in " + formatDuration(durationMs) + "]"));
    }

    public void printAssistantResponse(String content, long durationMs, String sessionId) {
        if (content != null && !content.isEmpty()) {
            System.out.println(content);
        }
        System.out.println();
        System.out.println(AnsiColors.dim("[session " + sessionId + " | completed in " + formatDuration(durationMs) + "]"));
    }

    public void printError(String message, Exception error) {
        System.err.println(AnsiColors.error("Error: ") + message);
        if (error != null) {
            System.err.println(AnsiColors.dim(error.getClass().getSimpleName() + ": " + error.getMessage()));
        }
    }

    public void printShutdown(String sessionId) {
        System.out.println();
        System.out.println(AnsiColors.success("Goodbye! ") + AnsiColors.dim("Session " + sessionId + " saved."));
    }

    public void printInterrupt() {
        System.out.println(AnsiColors.dim("^C"));
    }

    public void printCommandHelp(CommandRegistry registry) {
        System.out.println(registry.formatHelp());
    }

    public void printUnknownCommand(String input) {
        System.out.println(AnsiColors.warn("Unknown command: ") + input);
        System.out.println(AnsiColors.dim("Type /help for available commands."));
    }

    public void printCommandMatches(List<CommandHandler> matches) {
        System.out.print(AnsiColors.dim("Matches: "));
        for (int i = 0; i < matches.size(); i++) {
            if (i > 0) {
                System.out.print(AnsiColors.dim(", "));
            }
            System.out.print(AnsiColors.command("/" + matches.get(i).name()));
        }
        System.out.println();
    }

    public void printResolvedCommand(String commandName) {
        System.out.println(AnsiColors.dim("-> /" + commandName));
    }

    public void printCurrentSession(String sessionId) {
        System.out.println(AnsiColors.label("Session: ") + AnsiColors.value(sessionId));
    }

    public void printRecentSessions(List<WorkspaceSession> sessions, String currentSessionId) {
        if (sessions.isEmpty()) {
            System.out.println(AnsiColors.warn("No saved sessions found for this workspace."));
            return;
        }

        System.out.println(AnsiColors.banner("Recent Sessions:"));
        for (int i = 0; i < sessions.size(); i++) {
            WorkspaceSession session = sessions.get(i);
            String marker = session.sessionId().equals(currentSessionId) ? "*" : " ";
            System.out.println(String.format(
                " %s %2d. %s  %s",
                marker,
                i + 1,
                AnsiColors.value(session.sessionId()),
                AnsiColors.dim(SESSION_TIME_FORMAT.format(session.updatedAt()))
            ));
        }
    }

    public void printHint(String message) {
        System.out.println(AnsiColors.dim(message));
    }

    public void printSuccess(String label, String value) {
        System.out.println(AnsiColors.success(label) + AnsiColors.value(value));
    }

    public void printSessionTranscript(String sessionId, List<SessionTranscriptEntry> entries) {
        System.out.println(AnsiColors.banner("Resumed Session: ") + AnsiColors.value(sessionId));
        if (entries.isEmpty()) {
            System.out.println(AnsiColors.dim("No transcript preview available."));
            return;
        }

        for (SessionTranscriptEntry entry : entries) {
            String role = "ASSISTANT".equalsIgnoreCase(entry.role()) ? "assistant" : "user";
            String rendered = MarkdownCliRenderer.render(entry.content());
            System.out.println(AnsiColors.dim(role + "> ") + rendered);
        }
    }

    private String formatDuration(long ms) {
        if (ms < 1000) {
            return ms + "ms";
        }
        return String.format("%.2fs", ms / 1000.0);
    }
}
