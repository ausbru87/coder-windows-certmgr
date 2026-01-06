package com.coder.filepush;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoderCliExecutorTest {

    private CoderCliExecutor executor;
    private MockCommandRunner mockRunner;

    @BeforeEach
    void setUp() {
        executor = new CoderCliExecutor();
        mockRunner = new MockCommandRunner();
        executor.setCommandRunner(mockRunner);
    }

    @Test
    void testChecksumCalculation() {
        String data = "test file content\n";
        String checksum = executor.calculateChecksum(data.getBytes());
        
        // Known SHA-256 of "test file content\n"
        assertEquals("d90ef1651fd9e7563e1a1450a16bd784e9a7e2d3df0f5a798dfc1bdf70a64aea", checksum);
    }

    @Test
    void testParseWorkspaceList() {
        String output = """
            version mismatch: client v2.29.1+59cdd7e, server v2.28.6+df47153
            true
            WORKSPACE                           TEMPLATE       STATUS   HEALTHY
            austen/cert-pull-test             ec2-win-vm     Started  true
            austen/task-infallible-kare-c1ec  claude-runner  Started  true
            austen/task-silly-wozniak-9b67    claude-runner  Started  true
            austen/violet-toucan-67           kitchensink    Started  true
            """;
        
        List<String> workspaces = executor.parseWorkspaceList(output);
        
        assertEquals(4, workspaces.size());
        assertTrue(workspaces.contains("austen/cert-pull-test"));
        assertTrue(workspaces.contains("austen/violet-toucan-67"));
    }

    @Test
    void testListWorkspaces() {
        mockRunner.setResponse(new ProcessResult(0, """
            WORKSPACE                           TEMPLATE       STATUS
            owner/workspace1                   template1      Started
            owner/workspace2                   template2      Started
            """));
        
        List<String> workspaces = executor.listWorkspaces();
        
        assertEquals(2, workspaces.size());
        assertEquals("owner/workspace1", workspaces.get(0));
    }

    @Test
    void testParseChecksum() {
        String output = """
            version mismatch: client v2.29.1, server v2.28.6
            true
            d90ef1651fd9e7563e1a1450a16bd784e9a7e2d3df0f5a798dfc1bdf70a64aea  /home/coder/sample.txt
            """;
        
        String checksum = executor.parseChecksum(output, "/home/coder/sample.txt");
        
        assertEquals("d90ef1651fd9e7563e1a1450a16bd784e9a7e2d3df0f5a798dfc1bdf70a64aea", checksum);
    }

    @Test
    void testVerifyChecksumMatch() {
        String expectedChecksum = "d90ef1651fd9e7563e1a1450a16bd784e9a7e2d3df0f5a798dfc1bdf70a64aea";
        mockRunner.setResponse(new ProcessResult(0, 
            expectedChecksum + "  /home/coder/sample.txt"));
        
        boolean verified = executor.verifyFileExists("workspace", "/home/coder/sample.txt", expectedChecksum);
        
        assertTrue(verified);
    }

    @Test
    void testVerifyChecksumMismatch() {
        mockRunner.setResponse(new ProcessResult(0, 
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa  /home/coder/sample.txt"));
        
        boolean verified = executor.verifyFileExists("workspace", "/home/coder/sample.txt", 
            "d90ef1651fd9e7563e1a1450a16bd784e9a7e2d3df0f5a798dfc1bdf70a64aea");
        
        assertFalse(verified);
    }

    @Test
    void testPushFileSuccess(@TempDir Path tempDir) throws Exception {
        File testFile = tempDir.resolve("test.txt").toFile();
        Files.writeString(testFile.toPath(), "test content");
        
        mockRunner.setResponse(new ProcessResult(0, ""));
        
        boolean success = executor.pushFile("workspace", testFile, "/home/coder/test.txt");
        
        assertTrue(success);
    }

    @Test
    void testPushFileFailure(@TempDir Path tempDir) throws Exception {
        File testFile = tempDir.resolve("test.txt").toFile();
        Files.writeString(testFile.toPath(), "test content");
        
        mockRunner.setResponse(new ProcessResult(1, "error: connection failed"));
        
        boolean success = executor.pushFile("workspace", testFile, "/home/coder/test.txt");
        
        assertFalse(success);
    }

    // Simple mock implementation
    static class MockCommandRunner implements CommandRunner {
        private ProcessResult response = new ProcessResult(0, "");

        public void setResponse(ProcessResult response) {
            this.response = response;
        }

        @Override
        public ProcessResult run(List<String> command) {
            return response;
        }

        @Override
        public ProcessResult runWithInput(List<String> command, byte[] input) {
            return response;
        }
    }
}
