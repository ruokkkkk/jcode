package jcode.command;

import jcode.AnsiColors;
import jcode.JCodeConfig;

public class ModelCommand implements CommandHandler {

    private final JCodeConfig config;

    public ModelCommand(JCodeConfig config) {
        this.config = config;
    }

    @Override
    public String name() {
        return "model";
    }

    @Override
    public String description() {
        return "Show current model info";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        System.out.println(AnsiColors.label("Model:    ") + AnsiColors.value(config.getModelName()));
        String baseUrl = config.getBaseUrl();
        if (baseUrl != null && !baseUrl.isEmpty()) {
            System.out.println(AnsiColors.label("Endpoint: ") + AnsiColors.value(baseUrl));
        } else {
            System.out.println(AnsiColors.label("Endpoint: ") + AnsiColors.dim("OpenAI (default)"));
        }
        return true;
    }
}
