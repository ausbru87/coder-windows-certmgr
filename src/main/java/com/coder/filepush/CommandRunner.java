package com.coder.filepush;

import java.util.List;

public interface CommandRunner {
    ProcessResult run(List<String> command);
    ProcessResult runWithInput(List<String> command, byte[] input);
}
