package jcode.command;

public class ExitCommand implements CommandHandler {

    private final String name;

    public ExitCommand(String name) {
        this.name = name;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String description() {
        return "Exit jcode";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        return false; // signals REPL to stop
    }
}
