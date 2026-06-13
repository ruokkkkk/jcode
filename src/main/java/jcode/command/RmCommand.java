package jcode.command;

import io.agentscope.harness.agent.filesystem.AbstractFilesystem;
import jcode.AnsiColors;

public class RmCommand implements CommandHandler {

    @Override
    public String name() {
        return "rm";
    }

    @Override
    public String description() {
        return "Delete a workspace file (no shell)";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        String path = args == null ? "" : args.trim();
        if (path.isEmpty()) {
            System.out.println(AnsiColors.dim("Usage: /rm <path>"));
            return true;
        }

        AbstractFilesystem fs = context.agent().getWorkspaceManager().getFilesystem();
        if (fs == null) {
            System.out.println(AnsiColors.warn("Filesystem not available."));
            return true;
        }

        try {
            var result = fs.delete(context.sessionState().runtimeContext(), path);
            System.out.println(AnsiColors.success("Deleted: ") + AnsiColors.value(path));
            if (result != null && result.toString() != null && !result.toString().isBlank()) {
                System.out.println(AnsiColors.dim(result.toString()));
            }
        } catch (Exception e) {
            System.out.println(AnsiColors.warn("Delete failed: ") + AnsiColors.value(path));
            System.out.println(AnsiColors.dim(e.getClass().getSimpleName() + ": " + e.getMessage()));
        }

        return true;
    }
}
