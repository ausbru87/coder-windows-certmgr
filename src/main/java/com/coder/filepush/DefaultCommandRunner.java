package com.coder.filepush;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Default implementation of CommandRunner that executes commands via ProcessBuilder.
 * Handles command execution with timeout (30 seconds) and captures stdout/stderr.
 */
public class DefaultCommandRunner implements CommandRunner {

    @Override
    public ProcessResult run(List<String> command) {
        return runWithInput(command, null);
    }

    @Override
    public ProcessResult runWithInput(List<String> command, byte[] input) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            if (input != null) {
                try (var os = process.getOutputStream()) {
                    os.write(input);
                    os.flush();
                }
            }

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() > 0) output.append("\n");
                    output.append(line);
                }
            }

            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new ProcessResult(-1, "Timeout");
            }

            return new ProcessResult(process.exitValue(), output.toString());
        } catch (Exception e) {
            return new ProcessResult(-1, "Error: " + e.getMessage());
        }
    }
}
