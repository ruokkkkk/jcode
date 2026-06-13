package jcode.command;

import io.agentscope.core.session.Session;
import io.agentscope.core.state.SimpleSessionKey;
import jcode.AnsiColors;
import jcode.session.SessionTranscriptReader;
import jcode.session.WorkspaceSession;
import jcode.session.WorkspaceSessionStore;

import java.nio.file.Path;
import java.util.List;

public class ResumeCommand implements CommandHandler {

    private static final int DEFAULT_LIST_LIMIT = 10;

    private final Path workspaceRoot;
    private final String agentName;
    private final String userName;

    public ResumeCommand(
        Path workspaceRoot,
        String agentName,
        String userName
    ) {
        this.workspaceRoot = workspaceRoot;
        this.agentName = agentName;
        this.userName = userName;
    }

    @Override
    public String name() {
        return "resume";
    }

    @Override
    public String description() {
        return "Resume a recent workspace session by number or session ID";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        List<WorkspaceSession> recentSessions =
            WorkspaceSessionStore.listRecentSessions(workspaceRoot, agentName, userName, DEFAULT_LIST_LIMIT);

        String normalized = args == null ? "" : args.trim();
        if (normalized.isEmpty()) {
            if (recentSessions.isEmpty()) {
                System.out.println(AnsiColors.warn("No saved sessions found for this workspace."));
                return true;
            }
            System.out.println(AnsiColors.dim("Usage: /resume <number|session-id>"));
            System.out.println(AnsiColors.dim("Run /session list to see recent sessions."));
            return true;
        }

        String targetSessionId = resolveSessionId(normalized, recentSessions);
        if (targetSessionId == null) {
            System.out.println(AnsiColors.warn("Session not found: ") + normalized);
            System.out.println(AnsiColors.dim("Run /session list to see recent sessions."));
            return true;
        }

        if (targetSessionId.equals(context.sessionState().sessionId())) {
            System.out.println(AnsiColors.dim("Already using session " + targetSessionId + "."));
            return true;
        }

        reloadAgentState(context, targetSessionId);
        context.sessionState().switchTo(targetSessionId);
        context.renderer().printSuccess("Resumed session: ", targetSessionId);
        context.renderer().printSessionTranscript(
            targetSessionId,
            SessionTranscriptReader.readAllMessages(workspaceRoot, agentName, userName, targetSessionId)
        );
        return true;
    }

    private void reloadAgentState(CommandContext context, String targetSessionId) {
        context.agent().getDelegate().getMemory().clear();

        Session session = context.agent().getRuntimeContext() != null
            ? context.agent().getRuntimeContext().getSession()
            : null;
        if (session == null) {
            return;
        }

        context.agent().loadIfExists(session, SimpleSessionKey.of(targetSessionId));
    }

    private String resolveSessionId(String selector, List<WorkspaceSession> recentSessions) {
        try {
            int index = Integer.parseInt(selector);
            if (index >= 1 && index <= recentSessions.size()) {
                return recentSessions.get(index - 1).sessionId();
            }
        } catch (NumberFormatException ignored) {
            // Fall back to session-id lookup.
        }

        if (WorkspaceSessionStore.sessionExists(workspaceRoot, agentName, userName, selector)) {
            return selector;
        }
        return null;
    }
}
