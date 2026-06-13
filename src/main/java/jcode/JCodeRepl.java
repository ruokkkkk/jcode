package jcode;

import io.agentscope.core.model.ModelRegistry;
import io.agentscope.core.model.OpenAIChatModel;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import jcode.agent.AgentConversationService;
import jcode.command.ClearCommand;
import jcode.command.CommandContext;
import jcode.command.CommandRegistry;
import jcode.command.CompactCommand;
import jcode.command.ExitCommand;
import jcode.command.HelpCommand;
import jcode.command.DoctorCommand;
import jcode.command.ModelCommand;
import jcode.command.RmCommand;
import jcode.command.ResumeCommand;
import jcode.command.SessionCommand;
import jcode.filesystem.JCodeFilesystem;
import jcode.session.SessionState;
import jcode.shell.JCodeShell;
import jcode.ui.CliRenderer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class JCodeRepl implements AutoCloseable {

    private static final String VERSION = "0.1.0";
    private static final String AGENT_NAME = "jcode";

    private static final String DEFAULT_SYSTEM_PROMPT =
        "You are jcode, an expert software engineering assistant.\n" +
        "You help users write, read, edit, and understand code.\n\n" +
        "## Core Capabilities\n" +
        "- Read and write files in the current project\n" +
        "- Execute shell commands\n" +
        "- Search through code and memory\n" +
        "- Plan and execute multi-step tasks\n\n" +
        "## Guidelines\n" +
        "- Always prefer editing existing files over creating new ones\n" +
        "- Use concise, practical responses\n" +
        "- When writing code, follow the project's existing style\n" +
        "- Before making changes, read the relevant files first\n" +
        "- After making changes, verify they are correct\n" +
        "- If uncertain, ask clarifying questions\n\n" +
        "## Tool Usage\n" +
        "- Use read_file to examine existing code\n" +
        "- Use edit_file for precise modifications\n" +
        "- Use write_file only for new files\n" +
        "- Use grep_files to find code references\n" +
        "- Use glob_files to discover file patterns\n" +
        "- Use execute for build/test commands\n";

    private final AtomicReference<Consumer<String>> toolCallConsumerRef = new AtomicReference<>();
    private final JCodeShell shell;

    public JCodeRepl(JCodeConfig config) {
        String sessionId = config.getSessionId() != null
            ? config.getSessionId()
            : "jcode-" + UUID.randomUUID().toString().substring(0, 8);
        String userName = System.getProperty("user.name", "user");

        Path workspace = initWorkspace(config.getWorkspacePath());
        OpenAIChatModel model = buildModel(config);
        ModelRegistry.register("jcode-model", model);

        // Setup cross-platform filesystem with path normalization and shell adaptation
        JCodeFilesystem fs = new JCodeFilesystem(workspace);

        HarnessAgent agent = HarnessAgent.builder()
            .name(AGENT_NAME)
            .sysPrompt(DEFAULT_SYSTEM_PROMPT)
            .model("jcode-model")
            .workspace(workspace)
            .abstractFilesystem(fs)
            .hook(new jcode.agent.ToolCallHook(toolCallConsumerRef))
            .compaction(CompactionConfig.builder()
                .triggerMessages(30)
                .keepMessages(10)
                .flushBeforeCompact(true)
                .build())
            .build();

        SessionState sessionState = new SessionState(sessionId, userName);
        AgentConversationService conversationService = new AgentConversationService(agent, sessionState);
        CommandRegistry commandRegistry = buildCommandRegistry(config, workspace, userName);
        CliRenderer renderer = new CliRenderer();

        this.shell = new JCodeShell(
            conversationService,
            commandRegistry,
            sessionState,
            new CommandContext(null, renderer, commandRegistry, sessionState, config, agent),
            renderer,
            workspace.resolve(".jcode-history")
        );
    }

    private OpenAIChatModel buildModel(JCodeConfig config) {
        OpenAIChatModel.Builder modelBuilder = OpenAIChatModel.builder()
            .apiKey(config.getApiKey())
            .modelName(config.getModelName())
            .stream(true);

        String baseUrl = config.getBaseUrl();
        if (baseUrl != null && !baseUrl.isEmpty()) {
            modelBuilder.baseUrl(baseUrl);
        }
        return modelBuilder.build();
    }

    private CommandRegistry buildCommandRegistry(JCodeConfig config, Path workspace, String userName) {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new HelpCommand(registry));
        registry.register(new DoctorCommand());
        registry.register(new ModelCommand(config));
        registry.register(new SessionCommand(workspace, AGENT_NAME, userName));
        registry.register(new ResumeCommand(workspace, AGENT_NAME, userName));
        registry.register(new CompactCommand());
        registry.register(new RmCommand());
        registry.register(new ClearCommand());
        registry.register(new ExitCommand("exit"));
        registry.register(new ExitCommand("quit"));
        return registry;
    }

    private Path initWorkspace(String workspacePath) {
        Path workspace = Paths.get(workspacePath != null ? workspacePath : ".jcode/workspace");
        try {
            Files.createDirectories(workspace);
            Path agentsMd = workspace.resolve("AGENTS.md");
            if (!Files.exists(agentsMd)) {
                Files.writeString(agentsMd,
                    "# jcode - Java Coding Assistant\n\n" +
                    "You are jcode, a software engineering assistant running in a Java project.\n" +
                    "You have access to file operations, shell execution, and memory tools.\n\n" +
                    "## Behavior Guidelines\n" +
                    "- Be concise and practical in your responses\n" +
                    "- Always verify file contents before editing\n" +
                    "- Prefer small, focused edits over large rewrites\n" +
                    "- Use shell commands for build/test verification\n" +
                    "- Keep track of important context in memory\n");
            }
        } catch (Exception e) {
            System.err.println(AnsiColors.warn("Warning: Failed to initialize workspace: " + e.getMessage()));
        }
        return workspace;
    }

    public void run() {
        shell.run(VERSION);
    }

    @Override
    public void close() {
        shell.close();
    }

    public static void main(String[] args) {
        System.setProperty("org.jline.terminal.jansi", "true");
        System.setProperty("org.jline.terminal.jna", "true");
        System.setProperty("org.jline.terminal.conemu.ignore.type", "true");
        System.setProperty("org.jline.utils.Log.level", "WARN");

        try {
            JCodeConfig config = JCodeConfig.load();
            try (JCodeRepl repl = new JCodeRepl(config)) {
                repl.run();
            }
        } catch (Exception e) {
            System.err.println(AnsiColors.error("Failed to start jcode: ") + e.getMessage());
            System.err.println(
                "\n" +
                "Please ensure you have configured your OpenAI API key:\n" +
                "  Environment variable: " + AnsiColors.command("OPENAI_API_KEY") + "\n" +
                "  Or create src/main/resources/application.properties with:\n" +
                "    openai.api.key=your-key-here\n" +
                "    openai.model=gpt-4o\n");
            System.exit(1);
        }
    }
}
