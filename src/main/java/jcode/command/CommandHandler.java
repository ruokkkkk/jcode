package jcode.command;

/**
 * Interface for REPL slash-commands.
 * <p>
 * Implementations are self-describing (name + description) so that
 * help text can be generated automatically by {@link CommandRegistry}.
 */
public interface CommandHandler {

    /** The slash-command name without the leading '/'. e.g. "exit" */
    String name();

    /** One-line description shown in /help output. */
    String description();

    /**
     * Execute the command.
     *
     * @param args    any text after the command name (may be empty)
     * @param context runtime command context
     * @return {@code true} to continue the REPL, {@code false} to exit
     */
    boolean execute(String args, CommandContext context);
}
