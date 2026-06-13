package jcode.shell;

import jcode.command.CommandContext;
import jcode.command.CommandHandler;
import jcode.command.CommandRegistry;

import java.util.List;

public class CommandDispatcher {

    private final CommandRegistry registry;

    public CommandDispatcher(CommandRegistry registry) {
        this.registry = registry;
    }

    public boolean dispatch(String input, CommandContext context) {
        if ("/".equals(input)) {
            context.renderer().printCommandHelp(registry);
            return true;
        }

        if (input.matches("^/[a-zA-Z]+$")) {
            String prefix = input.substring(1);
            var exact = registry.find(prefix);
            if (exact.isPresent()) {
                return exact.get().execute("", context);
            }

            List<CommandHandler> matches = registry.getCommandsStartingWith(prefix);
            if (matches.size() == 1) {
                CommandHandler match = matches.get(0);
                context.renderer().printResolvedCommand(match.name());
                return match.execute("", context);
            }
            if (matches.size() > 1) {
                context.renderer().printCommandMatches(matches);
                return true;
            }
            context.renderer().printUnknownCommand(input);
            return true;
        }

        String[] parts = input.substring(1).split("\\s+", 2);
        String cmdName = parts[0];
        String cmdArgs = parts.length > 1 ? parts[1] : "";

        return registry.find(cmdName)
            .map(handler -> handler.execute(cmdArgs, context))
            .orElseGet(() -> {
                context.renderer().printUnknownCommand(input);
                return true;
            });
    }
}
