package jcode.session;

import java.nio.file.Path;
import java.time.Instant;

public record WorkspaceSession(
    String sessionId,
    Instant updatedAt,
    Path transcriptPath
) {}
