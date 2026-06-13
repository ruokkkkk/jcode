package jcode.command;

import jcode.AnsiColors;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Registry of available REPL commands.
 * Maintains insertion order so /help output is predictable.
 */
public class CommandRegistry {

    private final Map<String, CommandHandler> commands = new LinkedHashMap<>();

    /** Register a command. Overwrites any previous handler with the same name. */
    public void register(CommandHandler handler) {
        commands.put(handler.name(), handler);
    }

    /** Look up a command by its name (without the leading '/'). */
    public Optional<CommandHandler> find(String name) {
        return Optional.ofNullable(commands.get(name));
    }

    /** Generate formatted, colored help text for all registered commands. */
    public String formatHelp() {
        int maxLen = commands.keySet().stream()
            .mapToInt(String::length)
            .max()
            .orElse(8);

        StringBuilder sb = new StringBuilder();
        sb.append("\n").append(AnsiColors.banner("Commands:")).append("\n");

        for (CommandHandler cmd : commands.values()) {
            String padded = String.format("%-" + (maxLen + 2) + "s", "/" + cmd.name());
            sb.append("  ")
              .append(AnsiColors.command(padded))
              .append(AnsiColors.dim(" - " + cmd.description()))
              .append("\n");
        }

        sb.append("\n")
          .append(AnsiColors.dim("Just type your request and press Enter."))
          .append("\n")
          .append(AnsiColors.dim("jcode can read files, edit code, run commands, and more."))
          .append("\n");

        return sb.toString();
    }

    /** Get all commands whose name starts with the given prefix. */
    public List<CommandHandler> getCommandsStartingWith(String prefix) {
        return commands.values().stream()
            .filter(cmd -> cmd.name().startsWith(prefix))
            .toList();
    }

    /** Get all registered commands. */
    public List<CommandHandler> getAllCommands() {
        return List.copyOf(commands.values());
    }
}
