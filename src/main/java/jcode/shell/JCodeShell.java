package jcode.shell;

import jcode.agent.AgentConversationService;
import jcode.agent.ConversationTurn;
import jcode.command.CommandContext;
import jcode.command.CommandRegistry;
import jcode.session.SessionState;
import jcode.ui.CliRenderer;
import jcode.ui.ThinkingIndicator;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.reader.impl.history.DefaultHistory;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.widget.AutosuggestionWidgets;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

public class JCodeShell implements AutoCloseable {

    private final AgentConversationService conversationService;
    private final CommandContext commandContext;
    private final CliRenderer renderer;
    private final Terminal terminal;
    private final LineReader lineReader;
    private final CommandDispatcher commandDispatcher;
    private final SessionState sessionState;
    private final AtomicBoolean shutdownPrinted = new AtomicBoolean(false);
    private final Path historyFile;

    public JCodeShell(
        AgentConversationService conversationService,
        CommandRegistry commandRegistry,
        SessionState sessionState,
        CommandContext seedContext,
        CliRenderer renderer,
        Path historyFile
    ) {
        this.conversationService = conversationService;
        this.sessionState = sessionState;
        this.renderer = renderer;
        this.commandDispatcher = new CommandDispatcher(commandRegistry);
        this.historyFile = historyFile;

        try {
            this.terminal = TerminalBuilder.builder()
                .system(true)
                .jansi(true)
                .jna(true)
                .build();

            this.lineReader = LineReaderBuilder.builder()
                .terminal(terminal)
                .completer(new SlashCommandCompleter(commandRegistry))
                .history(new DefaultHistory())
                .variable(LineReader.KEYMAP, LineReader.EMACS)
                .variable(LineReader.LIST_MAX, 50)
                .variable(LineReader.MENU_COMPLETE, true)
                .variable(LineReader.HISTORY_FILE, historyFile)
                .option(LineReader.Option.AUTO_MENU, true)
                .option(LineReader.Option.AUTO_LIST, true)
                .option(LineReader.Option.AUTO_PARAM_SLASH, false)
                .option(LineReader.Option.AUTO_REMOVE_SLASH, false)
                .option(LineReader.Option.INSERT_TAB, false)
                .option(LineReader.Option.COMPLETE_IN_WORD, true)
                .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                .option(LineReader.Option.USE_FORWARD_SLASH, true)
                .option(LineReader.Option.EMPTY_WORD_OPTIONS, true)
                .appName("jcode")
                .build();

            AutosuggestionWidgets autosuggestionWidgets = new AutosuggestionWidgets(lineReader);
            autosuggestionWidgets.enable();

            // Force emacs keymap after autosuggestions to prevent vi keybindings from stealing input
            lineReader.setKeyMap(LineReader.EMACS);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize terminal: " + e.getMessage(), e);
        }

        this.commandContext = new CommandContext(
            lineReader,
            renderer,
            commandRegistry,
            sessionState,
            seedContext.config(),
            seedContext.agent()
        );
    }

    public void run(String version) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (shutdownPrinted.compareAndSet(false, true)) {
                System.out.println();
                System.out.println(jcode.AnsiColors.dim("Session " + sessionState.sessionId() + " saved."));
            }
        }));

        renderer.printWelcome(version, sessionState.sessionId(), commandContext.config());

        while (true) {
            try {
                String input = readUserInput();
                if (input == null) {
                    break;
                }

                String trimmed = input.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }

                if (trimmed.startsWith("/")) {
                    if (!commandDispatcher.dispatch(trimmed, commandContext)) {
                        break;
                    }
                    continue;
                }

                renderer.beginStreamingResponse();
                ThinkingIndicator indicator = new ThinkingIndicator(System.err);
                indicator.start();

                try {
                    ConversationTurn turn = conversationService.stream(trimmed, chunk -> {
                        indicator.stop();
                        renderer.appendAssistantChunk(chunk);
                    });
                    renderer.finishStreamingResponse(turn.durationMs(), sessionState.sessionId());
                } finally {
                    indicator.stop();
                }
            } catch (UserInterruptException e) {
                renderer.printInterrupt();
            } catch (EndOfFileException e) {
                break;
            } catch (Exception e) {
                renderer.printError(e.getMessage(), e);
            }
        }

        if (shutdownPrinted.compareAndSet(false, true)) {
            renderer.printShutdown(sessionState.sessionId());
        }
    }

    @Override
    public void close() {
        try {
            lineReader.getHistory().save();
        } catch (Exception ignored) {
            // ignore
        }
        try {
            terminal.close();
        } catch (Exception ignored) {
            // ignore
        }
    }

    private String readUserInput() {
        StringBuilder input = new StringBuilder();
        boolean firstLine = true;

        while (true) {
            String prompt = firstLine ? renderer.prompt() : jcode.AnsiColors.dim("... ") + jcode.AnsiColors.RESET;
            String line = lineReader.readLine(prompt);
            if (line == null) {
                return null;
            }

            String normalized = stripContinuationMarker(line);
            if (!input.isEmpty()) {
                input.append(System.lineSeparator());
            }
            input.append(normalized);

            if (!needsContinuation(input.toString(), line)) {
                return input.toString();
            }

            firstLine = false;
        }
    }

    private String stripContinuationMarker(String line) {
        if (line.endsWith("\\")) {
            return line.substring(0, line.length() - 1);
        }
        return line;
    }

    private boolean needsContinuation(String text, String latestLine) {
        if (latestLine.endsWith("\\")) {
            return true;
        }
        if (countOccurrences(text, "```") % 2 != 0) {
            return true;
        }
        return hasUnclosedBrackets(text);
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    private boolean hasUnclosedBrackets(String text) {
        int round = 0;
        int square = 0;
        int curly = 0;
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean escaped = false;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (ch == '\\') {
                escaped = true;
                continue;
            }
            if (ch == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                continue;
            }
            if (ch == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                continue;
            }
            if (inSingleQuote || inDoubleQuote) {
                continue;
            }
            switch (ch) {
                case '(' -> round++;
                case ')' -> round = Math.max(0, round - 1);
                case '[' -> square++;
                case ']' -> square = Math.max(0, square - 1);
                case '{' -> curly++;
                case '}' -> curly = Math.max(0, curly - 1);
                default -> {
                }
            }
        }

        return round > 0 || square > 0 || curly > 0 || inSingleQuote || inDoubleQuote;
    }
}
