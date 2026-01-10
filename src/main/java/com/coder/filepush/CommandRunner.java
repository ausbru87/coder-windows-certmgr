package com.coder.filepush;

import java.util.List;

/**
 * Interface for executing system commands.
 * Allows mocking in tests for isolated unit testing.
 */
public interface CommandRunner {
    ProcessResult run(List<String> command);
    ProcessResult runWithInput(List<String> command, byte[] input);
}
