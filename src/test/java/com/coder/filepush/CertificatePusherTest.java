package com.coder.filepush;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for CertificatePusher.
 * Uses mocked CommandRunner to avoid requiring actual Coder workspace.
 */
class CertificatePusherTest {

    private CertificatePusher pusher;
    private MockCommandRunner mockRunner;

    @BeforeEach
    void setUp() {
        pusher = new CertificatePusher();
        mockRunner = new MockCommandRunner();
        pusher.setCommandRunner(mockRunner);
    }

    @Test
    void testPushCertToWorkspace() {
        mockRunner.setResponse(new ProcessResult(0, ""));
        
        byte[] certData = "test cert data".getBytes();
        boolean success = pusher.pushCertificate("workspace", certData, "/home/coder/.pki/cert.p12");
        
        assertTrue(success);
    }

    @Test
    void testPushCertToWorkspaceFailure() {
        mockRunner.setResponse(new ProcessResult(1, "Connection failed"));
        
        byte[] certData = "test cert data".getBytes();
        boolean success = pusher.pushCertificate("workspace", certData, "/home/coder/.pki/cert.p12");
        
        assertFalse(success);
    }

    @Test
    void testSetCertPermissions() {
        mockRunner.setResponse(new ProcessResult(0, ""));
        
        boolean success = pusher.setPermissions("workspace", "/home/coder/.pki/cert.p12", "600");
        
        assertTrue(success);
    }

    @Test
    void testVerifyCertPermissions() {
        // Mock `stat` output showing 600 permissions
        mockRunner.setResponse(new ProcessResult(0, "600"));
        
        boolean verified = pusher.verifyPermissions("workspace", "/home/coder/.pki/cert.p12", "600");
        
        assertTrue(verified);
    }

    @Test
    void testVerifyCertPermissionsWrong() {
        // Mock `stat` output showing wrong permissions
        mockRunner.setResponse(new ProcessResult(0, "644"));
        
        boolean verified = pusher.verifyPermissions("workspace", "/home/coder/.pki/cert.p12", "600");
        
        assertFalse(verified);
    }

    @Test
    void testInstallCertOnLinux() {
        // "test cert data" SHA-256 = fd27d556ef80671e1de4a409c4927f0c37e13b68ba916e3d39fa23283fd93393
        mockRunner.setResponses(List.of(
            new ProcessResult(0, ""),  // mkdir
            new ProcessResult(0, ""),  // push cert
            new ProcessResult(0, ""),  // chmod
            new ProcessResult(0, "fd27d556ef80671e1de4a409c4927f0c37e13b68ba916e3d39fa23283fd93393  /home/coder/.pki/cert.p12")  // checksum
        ));
        
        byte[] certData = "test cert data".getBytes();
        CertificatePusher.InstallResult result = pusher.installCertificate(
            "workspace", certData, "cert.p12", "testpass".toCharArray()
        );
        
        assertTrue(result.success());
    }

    // Simple mock implementation
    static class MockCommandRunner implements CommandRunner {
        private ProcessResult response = new ProcessResult(0, "");
        private List<ProcessResult> responses;
        private int responseIndex = 0;

        public void setResponse(ProcessResult response) {
            this.response = response;
            this.responses = null;
        }

        public void setResponses(List<ProcessResult> responses) {
            this.responses = responses;
            this.responseIndex = 0;
        }

        @Override
        public ProcessResult run(List<String> command) {
            if (responses != null && responseIndex < responses.size()) {
                return responses.get(responseIndex++);
            }
            return response;
        }

        @Override
        public ProcessResult runWithInput(List<String> command, byte[] input) {
            return run(command);
        }
    }
}
