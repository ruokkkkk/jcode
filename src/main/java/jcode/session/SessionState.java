package jcode.session;

import io.agentscope.core.agent.RuntimeContext;

public class SessionState {

    private final String userName;
    private String sessionId;
    private RuntimeContext runtimeContext;

    public SessionState(String sessionId, String userName) {
        this.userName = userName;
        switchTo(sessionId);
    }

    public String sessionId() {
        return sessionId;
    }

    public RuntimeContext runtimeContext() {
        return runtimeContext;
    }

    public void switchTo(String sessionId) {
        this.sessionId = sessionId;
        this.runtimeContext = RuntimeContext.builder()
            .sessionId(sessionId)
            .userId(userName)
            .build();
    }
}
