package jcode.command;

import jcode.AnsiColors;

public class ClearCommand implements CommandHandler {

    @Override
    public String name() {
        return "clear";
    }

    @Override
    public String description() {
        return "Clear screen";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        System.out.print("\033[H\033[2J");
        System.out.flush();
        System.out.println(AnsiColors.dim("Screen cleared."));
        return true;
    }
}
