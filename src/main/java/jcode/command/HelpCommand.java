package jcode.command;

public class HelpCommand implements CommandHandler {

    private final CommandRegistry registry;

    public HelpCommand(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public String description() {
        return "Show this help";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        context.renderer().printCommandHelp(registry);
        return true;
    }
}
