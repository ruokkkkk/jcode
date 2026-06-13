package jcode.shell;

import jcode.command.CommandHandler;
import jcode.command.CommandRegistry;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;

import java.util.List;

public class SlashCommandCompleter implements Completer {

    private final CommandRegistry registry;

    public SlashCommandCompleter(CommandRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        String buffer = line.line();
        String word = line.word();

        if (!buffer.startsWith("/")) {
            return;
        }

        String prefix = (word != null && word.startsWith("/")) ? word.substring(1) : buffer.substring(1);
        for (CommandHandler cmd : registry.getAllCommands()) {
            if (prefix.isEmpty() || cmd.name().startsWith(prefix)) {
                candidates.add(new Candidate(
                    "/" + cmd.name(),
                    "/" + cmd.name(),
                    null,
                    cmd.description(),
                    null,
                    null,
                    true
                ));
            }
        }
    }
}
