package jcode;

import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ModelRegistry;
import io.agentscope.core.model.OpenAIChatModel;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public class CompactCommandTest {

    public static void main(String[] args) {
        System.out.println("Testing execute tool...");
        try {
            JCodeConfig config = JCodeConfig.load();
            Path workspace = Paths.get(".jcode/test-workspace").toAbsolutePath();
            Files.createDirectories(workspace);

            OpenAIChatModel model = OpenAIChatModel.builder()
                .apiKey(config.getApiKey())
                .modelName(config.getModelName())
                .build();
            ModelRegistry.register("jcode-model2", model);

            HarnessAgent agent = HarnessAgent.builder()
                .name("jcode")
                .sysPrompt("You are a test agent.")
                .model("jcode-model2")
                .workspace(workspace)
                .compaction(CompactionConfig.builder()
                    .triggerMessages(30)
                    .keepMessages(10)
                    .flushBeforeCompact(true)
                    .build())
                .build();

            Toolkit toolkit = agent.getDelegate().getToolkit();

            runCommand(toolkit, "echo hello_world", workspace);
            runCommand(toolkit, "dir", workspace);
            runCommand(toolkit, "del readme1.txt", workspace);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void runCommand(Toolkit toolkit, String command, Path workDir) {
        System.out.println("\n=== Running: " + command + " ===");
        try {
            Map<String, Object> arguments = new HashMap<>();
            arguments.put("command", command);
            arguments.put("working_directory", ".");
            arguments.put("timeout", 30);

            ToolUseBlock toolUseBlock = ToolUseBlock.builder()
                .name("execute")
                .input(arguments)
                .build();

            ToolCallParam callParam = ToolCallParam.builder()
                .toolUseBlock(toolUseBlock)
                .build();

            ToolResultBlock result = (ToolResultBlock) toolkit.callTool(callParam).block();
            String text = result.getOutput().stream()
                .map(b -> ((io.agentscope.core.message.TextBlock) b).getText())
                .collect(java.util.stream.Collectors.joining());
            System.out.println("Content: " + text);
        } catch (Throwable t) {
            System.out.println("❌ Exception: " + t.getMessage());
            if (t.getCause() != null) {
                System.out.println("  Cause: " + t.getCause().getMessage());
            }
        }
    }
}
