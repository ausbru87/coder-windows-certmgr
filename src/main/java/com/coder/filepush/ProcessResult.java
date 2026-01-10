package com.coder.filepush;

/**
 * Result of a command execution containing exit code and output.
 */
public record ProcessResult(int exitCode, String output) {}
