package jcode.ui;

import jcode.AnsiColors;

import java.io.PrintStream;

public class ThinkingIndicator implements AutoCloseable {

    private static final String[] WORDS = {
        "Thinking",
        "Analyzing",
        "Processing",
        "Working"
    };

    private static final String[] FRAMES = { "|", "/", "-", "\\" };

    private final PrintStream out;
    private volatile boolean running;
    private Thread thread;

    public ThinkingIndicator(PrintStream out) {
        this.out = out;
    }

    public void start() {
        if (thread != null && thread.isAlive()) return;
        running = true;
        long startTime = System.currentTimeMillis();

        thread = new Thread(() -> {
            int frameIdx = 0;
            int wordIdx = 0;
            long lastWordSwitch = System.currentTimeMillis();

            while (running) {
                String frame = FRAMES[frameIdx % FRAMES.length];
                String word = WORDS[wordIdx % WORDS.length];

                out.print("\r\033[K" + AnsiColors.dim(frame + " " + word + "…"));
                out.flush();

                frameIdx++;
                if (System.currentTimeMillis() - lastWordSwitch > 2000) {
                    wordIdx++;
                    lastWordSwitch = System.currentTimeMillis();
                }

                try {
                    Thread.sleep(80);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "thinking-indicator");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try {
                thread.interrupt();
                thread.join(500);
            } catch (InterruptedException ignored) {
            }
            thread = null;
        }
        out.print("\r" + "\033[K");
        out.flush();
    }

    @Override
    public void close() {
        stop();
    }
}
