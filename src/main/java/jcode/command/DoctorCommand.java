package jcode.command;

import io.agentscope.harness.agent.filesystem.AbstractFilesystem;
import io.agentscope.harness.agent.filesystem.local.LocalFilesystemWithShell;
import jcode.AnsiColors;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class DoctorCommand implements CommandHandler {

    @Override
    public String name() {
        return "doctor";
    }

    @Override
    public String description() {
        return "Diagnose filesystem/shell execution capabilities";
    }

    @Override
    public boolean execute(String args, CommandContext context) {
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        System.out.println(AnsiColors.banner("Doctor"));
        System.out.println(AnsiColors.label("Time:      ") + AnsiColors.dim(now));
        System.out.println(AnsiColors.label("Session:   ") + AnsiColors.value(context.sessionState().sessionId()));

        Path workspace = context.agent().getWorkspaceManager().getWorkspace();
        System.out.println(AnsiColors.label("Workspace: ") + AnsiColors.value(String.valueOf(workspace)));

        var fs = context.agent().getWorkspaceManager().getFilesystem();
        String fsType = fs != null ? fs.getClass().getName() : "<null>";
        System.out.println(AnsiColors.label("Filesystem:") + " " + AnsiColors.value(fsType));

        String heuristic = fsType.toLowerCase().contains("shell") ? "shell-capable (heuristic)" : "unknown";
        System.out.println(AnsiColors.label("FS hint:   ") + AnsiColors.dim(heuristic));

        System.out.println();
        System.out.println(AnsiColors.banner("Shell Probes"));
        probeHarnessExecute(context, fs);
        probe("powershell", List.of(
            "powershell",
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            "Write-Output ok"
        ));
        probe("cmd", List.of(
            "cmd",
            "/c",
            "echo ok"
        ));

        System.out.println();
        System.out.println(AnsiColors.dim("If tools fail with 'unable to run shell program', it usually means the host cannot spawn the shell process or the harness filesystem is not shell-capable."));
        return true;
    }

    private void probeHarnessExecute(CommandContext context, AbstractFilesystem fs) {
        if (!(fs instanceof LocalFilesystemWithShell shellFs)) {
            System.out.println(AnsiColors.dim("harness.execute: skipped (filesystem is not LocalFilesystemWithShell)"));
            return;
        }

        try {
            var resp = shellFs.execute(context.sessionState().runtimeContext(), "echo ok", 5);
            boolean ok = resp != null && resp.isSuccess() && resp.output() != null && resp.output().toLowerCase().contains("ok");
            if (ok) {
                System.out.println(AnsiColors.success("harness.execute: ") + AnsiColors.dim("OK"));
            } else {
                System.out.println(AnsiColors.warn("harness.execute: ") + AnsiColors.dim("FAILED"));
                if (resp != null) {
                    System.out.println(AnsiColors.dim("exit=" + resp.exitCode() + " truncated=" + resp.truncated()));
                    if (resp.output() != null && !resp.output().isBlank()) {
                        System.out.println(AnsiColors.dim(resp.output().trim()));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println(AnsiColors.warn("harness.execute: ") + AnsiColors.dim("FAILED (" + e.getClass().getSimpleName() + ")"));
            String msg = e.getMessage();
            if (msg != null && !msg.isBlank()) {
                System.out.println(AnsiColors.dim(msg));
            }
        }
    }

    private void probe(String label, List<String> command) {
        try {
            Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();

            String output = readAll(process.getInputStream());
            int exit = process.waitFor();

            if (exit == 0 && output.toLowerCase().contains("ok")) {
                System.out.println(AnsiColors.success(label + ": ") + AnsiColors.dim("OK"));
            } else {
                System.out.println(AnsiColors.warn(label + ": ") + AnsiColors.dim("FAILED (exit=" + exit + ")"));
                if (!output.isBlank()) {
                    System.out.println(AnsiColors.dim(output.trim()));
                }
            }
        } catch (Exception e) {
            System.out.println(AnsiColors.warn(label + ": ") + AnsiColors.dim("FAILED (" + e.getClass().getSimpleName() + ")"));
            String msg = e.getMessage();
            if (msg != null && !msg.isBlank()) {
                System.out.println(AnsiColors.dim(msg));
            }
        }
    }

    private String readAll(InputStream is) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) >= 0) {
            bos.write(buf, 0, n);
        }
        return bos.toString(StandardCharsets.UTF_8);
    }
}
