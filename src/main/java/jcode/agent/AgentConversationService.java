package jcode.agent;

import io.agentscope.core.agent.EventType;
import io.agentscope.core.agent.StreamOptions;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.harness.agent.HarnessAgent;
import jcode.ui.MarkdownCliRenderer;
import jcode.session.SessionState;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class AgentConversationService {

    private final HarnessAgent agent;
    private final SessionState sessionState;
    private final AtomicReference<Consumer<String>> toolCallConsumerRef = new AtomicReference<>();
    private final ToolCallHook toolCallHook = new ToolCallHook(toolCallConsumerRef);

    public AgentConversationService(HarnessAgent agent, SessionState sessionState) {
        this.agent = agent;
        this.sessionState = sessionState;
    }

    public ConversationTurn send(String input) throws Exception {
        Msg userMsg = Msg.builder()
            .role(MsgRole.USER)
            .textContent(input)
            .build();

        long startTime = System.currentTimeMillis();
        Msg response = agent.call(userMsg, sessionState.runtimeContext()).block();
        long durationMs = System.currentTimeMillis() - startTime;

        String content = response != null ? response.getTextContent() : null;
        return new ConversationTurn(content, durationMs);
    }

    public ConversationTurn stream(String input, Consumer<String> chunkConsumer) {
        Msg userMsg = Msg.builder()
            .role(MsgRole.USER)
            .textContent(input)
            .build();

        StreamOptions options = StreamOptions.builder()
            .eventTypes(EventType.AGENT_RESULT, EventType.REASONING)
            .incremental(true)
            .build();

        // Wire the consumer to the hook before streaming
        toolCallConsumerRef.set(chunkConsumer);
        toolCallHook.reset();

        StringBuilder content = new StringBuilder();
        long startTime = System.currentTimeMillis();
        java.util.concurrent.atomic.AtomicBoolean renderedOnce = new java.util.concurrent.atomic.AtomicBoolean(false);

        try {
            agent.stream(List.of(userMsg), options, sessionState.runtimeContext())
                .doOnNext(event -> {
                    String text = event.getMessage() != null ? event.getMessage().getTextContent() : null;
                    if (text == null || text.isEmpty()) {
                        return;
                    }

                    if (event.getType() == EventType.REASONING) {
                        return;
                    }

                    if (event.getType() == EventType.AGENT_RESULT) {
                        // Accumulate text content
                        int alreadyShown = content.length();
                        if (text.length() > alreadyShown && text.startsWith(content.toString())) {
                            content.append(text.substring(alreadyShown));
                        } else if (alreadyShown == 0) {
                            content.append(text);
                        }
                    }
                })
                .doOnComplete(() -> {
                    // Render the full Markdown response exactly once at end
                    if (renderedOnce.compareAndSet(false, true)) {
                        toolCallHook.flushSummaries();
                        String renderedText = MarkdownCliRenderer.render(content.toString());
                        if (renderedText != null && !renderedText.isEmpty()) {
                            chunkConsumer.accept(renderedText);
                        }
                    }
                })
                .blockLast();
        } finally {
            toolCallConsumerRef.set(null);
        }

        long durationMs = System.currentTimeMillis() - startTime;
        return new ConversationTurn(content.toString(), durationMs);
    }
}
