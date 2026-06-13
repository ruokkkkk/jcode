package jcode.session;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class SessionTranscriptReader {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SessionTranscriptReader() {}

    public static List<SessionTranscriptEntry> readAllMessages(
        Path workspaceRoot,
        String agentName,
        String userName,
        String sessionId
    ) {
        Path transcript = resolveTranscript(workspaceRoot, agentName, userName, sessionId);
        if (transcript == null || !Files.exists(transcript)) {
            return List.of();
        }

        try {
            List<String> lines = Files.readAllLines(transcript);
            List<SessionTranscriptEntry> entries = new ArrayList<>();
            for (String line : lines) {
                if (line == null || line.isBlank()) {
                    continue;
                }
                JsonNode node = MAPPER.readTree(line);
                if (!"message".equals(node.path("type").asText())) {
                    continue;
                }
                String role = node.path("role").asText();
                String content = node.path("content").asText("");
                entries.add(new SessionTranscriptEntry(role, content));
            }
            return List.copyOf(entries);
        } catch (IOException e) {
            return List.of();
        }
    }

    private static Path resolveTranscript(Path workspaceRoot, String agentName, String userName, String sessionId) {
        Path shared = workspaceRoot.resolve("agents").resolve(agentName).resolve("sessions").resolve(sessionId + ".jsonl");
        if (Files.exists(shared)) {
            return shared;
        }
        if (userName != null && !userName.isBlank()) {
            Path userScoped = workspaceRoot.resolve(userName)
                .resolve("agents")
                .resolve(agentName)
                .resolve("sessions")
                .resolve(sessionId + ".jsonl");
            if (Files.exists(userScoped)) {
                return userScoped;
            }
        }
        return null;
    }
}
