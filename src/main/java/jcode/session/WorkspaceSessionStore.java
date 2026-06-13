package jcode.session;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WorkspaceSessionStore {

    private WorkspaceSessionStore() {}

    public static List<WorkspaceSession> listRecentSessions(Path workspaceRoot, String agentName, String userName, int limit) {
        Map<String, WorkspaceSession> sessions = new LinkedHashMap<>();

        for (Path sessionDir : sessionDirectories(workspaceRoot, agentName, userName)) {
            collectSessions(sessionDir, sessions);
        }

        return sessions.values().stream()
            .sorted(Comparator.comparing(WorkspaceSession::updatedAt).reversed())
            .limit(Math.max(limit, 1))
            .toList();
    }

    public static boolean sessionExists(Path workspaceRoot, String agentName, String userName, String sessionId) {
        return listRecentSessions(workspaceRoot, agentName, userName, Integer.MAX_VALUE).stream()
            .anyMatch(session -> session.sessionId().equals(sessionId));
    }

    private static List<Path> sessionDirectories(Path workspaceRoot, String agentName, String userName) {
        List<Path> paths = new ArrayList<>();
        paths.add(workspaceRoot.resolve("agents").resolve(agentName).resolve("sessions"));
        if (userName != null && !userName.isBlank()) {
            paths.add(workspaceRoot.resolve(userName).resolve("agents").resolve(agentName).resolve("sessions"));
        }
        return paths;
    }

    private static void collectSessions(Path sessionDir, Map<String, WorkspaceSession> sessions) {
        if (!Files.isDirectory(sessionDir)) {
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(sessionDir, "*.jsonl")) {
            for (Path file : stream) {
                String fileName = file.getFileName().toString();
                if (fileName.endsWith(".log.jsonl")) {
                    continue;
                }

                String sessionId = fileName.substring(0, fileName.length() - ".jsonl".length());
                FileTime lastModified = Files.getLastModifiedTime(file);
                Instant updatedAt = lastModified.toInstant();

                WorkspaceSession existing = sessions.get(sessionId);
                if (existing == null || updatedAt.isAfter(existing.updatedAt())) {
                    sessions.put(sessionId, new WorkspaceSession(sessionId, updatedAt, file));
                }
            }
        } catch (IOException ignored) {
            // Ignore unreadable session directories so the REPL remains usable.
        }
    }
}
