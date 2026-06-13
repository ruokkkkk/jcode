package jcode.command;

import jcode.AnsiColors;
import jcode.session.WorkspaceSession;
import jcode.session.WorkspaceSessionStore;
import org.jline.reader.LineReader;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class SessionCommand implements CommandHandler {

    private static final int PAGE_SIZE = 10;
    private static final int DEFAULT_LIST_LIMIT = 50;

    private final Path workspaceRoot;
    private final String agentName;
    private final String userName;

    public SessionCommand(Path workspaceRoot, String agentName, String userName) {
        this.workspaceRoot = workspaceRoot;
        this.agentName = agentName;
        this.userName = userName;
    }

    @Override
    public String name() {
        return "session";
    }

    @Override
    public String description() {
        return "List recent workspace sessions (j/k to scroll)";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        String normalized = args == null ? "" : args.trim();
        if (normalized.isEmpty() || "list".equalsIgnoreCase(normalized) || "recent".equalsIgnoreCase(normalized)) {
            List<WorkspaceSession> sessions =
                WorkspaceSessionStore.listRecentSessions(workspaceRoot, agentName, userName, DEFAULT_LIST_LIMIT);
            if (sessions.isEmpty()) {
                context.renderer().printHint("No saved sessions found.");
                return true;
            }
            paginateSessions(sessions, context);
            return true;
        }

        context.renderer().printHint("Usage: /session [list]");
        return true;
    }

    private void paginateSessions(List<WorkspaceSession> sessions, CommandContext context) {
        LineReader reader = context.lineReader();
        int total = sessions.size();
        int page = 0;
        int totalPages = (total + PAGE_SIZE - 1) / PAGE_SIZE;
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

        while (true) {
            int from = page * PAGE_SIZE;
            int to = Math.min(from + PAGE_SIZE, total);

            System.out.println();
            System.out.println(AnsiColors.banner("Recent Sessions")
                + AnsiColors.dim(String.format("  (%d-%d of %d)", from + 1, to, total)));
            System.out.println(AnsiColors.dim("  j/k: scroll  g/G: first/last  q/Enter: exit"));
            System.out.println();

            for (int i = from; i < to; i++) {
                WorkspaceSession session = sessions.get(i);
                String marker = session.sessionId().equals(context.sessionState().sessionId())
                    ? AnsiColors.success("*") : " ";
                System.out.println(String.format(
                    " %s %2d. %s  %s",
                    marker,
                    i + 1,
                    AnsiColors.value(session.sessionId()),
                    AnsiColors.dim(fmt.format(session.updatedAt()))
                ));
            }

            System.out.println();
            System.out.print(AnsiColors.dim(String.format("Page %d/%d — j/k: scroll  q: quit", page + 1, totalPages)));

            // Temporarily switch to emacs keymap so G/j/k are treated as plain input
            String savedKeymap = reader.getKeyMap();
            reader.setKeyMap(LineReader.EMACS);

            String input;
            try {
                input = reader.readLine("");
            } catch (Exception e) {
                reader.setKeyMap(savedKeymap);
                break;
            }

            if (input == null || input.equalsIgnoreCase("q") || input.isEmpty()) {
                reader.setKeyMap(savedKeymap);
                break;
            }
            String cmd = input.trim().toLowerCase();
            if ("j".equals(cmd)) {
                if (page < totalPages - 1) page++;
            } else if ("k".equals(cmd)) {
                if (page > 0) page--;
            } else if ("g".equals(cmd)) {
                page = 0;
            } else if ("gg".equals(cmd)) {
                page = totalPages - 1;
            }

            reader.setKeyMap(savedKeymap);
        }

        System.out.println();
    }
}
