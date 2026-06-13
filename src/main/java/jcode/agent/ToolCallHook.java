package jcode.agent;

import io.agentscope.core.hook.Hook;
import io.agentscope.core.hook.HookEvent;
import io.agentscope.core.hook.PreActingEvent;
import io.agentscope.core.message.ToolUseBlock;
import jcode.AnsiColors;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Hook that intercepts tool call events during agent streaming
 * and collects them for consolidated output.
 *
 * Write operations (edit_file, write_file) are emitted immediately.
 * Read/search/execute operations are collected and summarized.
 */
public class ToolCallHook implements Hook {

    private final AtomicReference<Consumer<String>> consumerRef;
    // Per-stream state for collapsing
    private final Set<String> readPaths = new LinkedHashSet<>();
    private final Set<String> searchPatterns = new LinkedHashSet<>();
    private final Set<String> executedCommands = new LinkedHashSet<>();
    private final AtomicBoolean flushing = new AtomicBoolean(false);

    public ToolCallHook(AtomicReference<Consumer<String>> consumerRef) {
        this.consumerRef = consumerRef;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends HookEvent> Mono<T> onEvent(T event) {
        if (!(event instanceof PreActingEvent preActing)) {
            return Mono.just(event);
        }

        ToolUseBlock toolUse = preActing.getToolUse();
        if (toolUse == null) {
            return Mono.just(event);
        }

        String toolName = toolUse.getName();
        Map<String, Object> input = toolUse.getInput();
        if (input == null) {
            input = Collections.emptyMap();
        }

        Consumer<String> consumer = consumerRef.get();

        // Track for collapsing (read/grep/execute — the noisy ones)
        if ("read_file".equals(toolName)) {
            readPaths.add(input.getOrDefault("path", "unknown").toString());
            return Mono.just(event);
        }
        if ("glob_files".equals(toolName)) {
            readPaths.add("glob:" + input.getOrDefault("pattern", "").toString());
            return Mono.just(event);
        }
        if ("list_files".equals(toolName)) {
            readPaths.add("list:" + input.getOrDefault("path", ".").toString());
            return Mono.just(event);
        }
        if ("grep_files".equals(toolName)) {
            searchPatterns.add(input.getOrDefault("pattern", "").toString());
            return Mono.just(event);
        }
        if ("execute".equals(toolName)) {
            executedCommands.add(input.getOrDefault("command", "").toString());
            return Mono.just(event);
        }

        // For write operations, emit immediately with details
        if (consumer != null) {
            String formatted = ToolCallFormatter.format(toolName, input);
            if (formatted != null && !formatted.isEmpty()) {
                consumer.accept(formatted);
            }
        }
        return Mono.just(event);
    }

    /**
     * Flush collected state and emit consolidated summary.
     * Call this before the LLM text response starts streaming.
     */
    void flushSummaries() {
        if (flushing.getAndSet(true)) {
            return; // already flushed
        }

        Consumer<String> consumer = consumerRef.get();
        if (consumer == null) return;

        // Count collapsed categories
        int realReads = 0, globCount = 0, listCount = 0;
        for (String key : readPaths) {
            if (key.startsWith("glob:")) globCount++;
            else if (key.startsWith("list:")) listCount++;
            else realReads++;
        }

        int totalReadOps = realReads + globCount + listCount;
        int totalSearchOps = searchPatterns.size();
        int totalExecOps = executedCommands.size();
        int totalCollapsed = totalReadOps + totalSearchOps + totalExecOps;

        if (totalCollapsed > 0) {
            StringBuilder sb = new StringBuilder();
            sb.append(AnsiColors.dim("  "));
            List<String> parts = new ArrayList<>();
            if (totalReadOps > 0) {
                parts.add(totalReadOps + " read" + (totalReadOps != 1 ? "s" : ""));
            }
            if (totalSearchOps > 0) {
                parts.add(totalSearchOps + " search" + (totalSearchOps != 1 ? "es" : ""));
            }
            if (totalExecOps > 0) {
                parts.add(totalExecOps + " command" + (totalExecOps != 1 ? "s" : ""));
            }
            sb.append(String.join(", ", parts));
            consumer.accept(sb.toString());
        }
    }

    void reset() {
        readPaths.clear();
        searchPatterns.clear();
        executedCommands.clear();
        flushing.set(false);
    }

    @Override
    public List<Object> tools() {
        return Collections.emptyList();
    }

    @Override
    public int priority() {
        return 100;
    }
}
