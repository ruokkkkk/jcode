package jcode.command;

import io.agentscope.harness.agent.HarnessAgent;
import jcode.JCodeConfig;
import jcode.session.SessionState;
import jcode.ui.CliRenderer;
import org.jline.reader.LineReader;

public record CommandContext(
    LineReader lineReader,
    CliRenderer renderer,
    CommandRegistry registry,
    SessionState sessionState,
    JCodeConfig config,
    HarnessAgent agent
) {}
