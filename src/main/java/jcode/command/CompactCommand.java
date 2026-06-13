package jcode.command;

import io.agentscope.core.memory.Memory;
import jcode.AnsiColors;

/**
 * Shows conversation statistics and allows clearing history.
 * <p>
 * Compaction is handled automatically by the HarnessAgent's CompactionConfig,
 * so this command focuses on giving the user visibility and manual control.
 */
public class CompactCommand implements CommandHandler {

    @Override
    public String name() {
        return "compact";
    }

    @Override
    public String description() {
        return "Show conversation stats / clear history";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        Memory memory = context.agent().getDelegate().getMemory();
        int messageCount = memory.getMessages().size();

        System.out.println(AnsiColors.label("Messages in context: ")
            + AnsiColors.value(String.valueOf(messageCount)));
        System.out.println(AnsiColors.dim(
            "Auto-compaction triggers at 30 messages, keeping the latest 10."));

        if ("clear".equalsIgnoreCase(args.trim())) {
            memory.clear();
            System.out.println(AnsiColors.success("Done: ") + AnsiColors.dim("Conversation history cleared."));
        } else if (messageCount > 0) {
            System.out.println(AnsiColors.dim(
                "Use /compact clear to manually clear all history."));
        }

        return true;
    }
}
