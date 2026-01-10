package com.coder.filepush;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;

/**
 * Pushes certificates to Coder workspaces and installs them.
 */
public class CertificatePusher {

    private static final String CODER_CLI = "coder";
    private static final String INSTALL_PATH = "/home/coder/.pki";
    
    private CommandRunner commandRunner = new DefaultCommandRunner();
    private boolean debug = false;

    public void setCommandRunner(CommandRunner commandRunner) {
        this.commandRunner = commandRunner;
    }

    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    /**
     * Result of certificate installation.
     */
    public record InstallResult(
        boolean success,
        boolean pushed,
        boolean permissionsSet,
        boolean verified,
        String remotePath,
        String error
    ) {
        public static InstallResult failure(String error) {
            return new InstallResult(false, false, false, false, null, error);
        }
    }

    /**
     * Install a certificate on the workspace.
     */
    public InstallResult installCertificate(String workspace, byte[] certData, String filename, char[] password) {
        String remotePath = INSTALL_PATH + "/" + filename;

        // 1. Create directory
        if (!createDirectory(workspace, INSTALL_PATH)) {
            return InstallResult.failure("Failed to create directory: " + INSTALL_PATH);
        }

        // 2. Push certificate
        if (!pushCertificate(workspace, certData, remotePath)) {
            return InstallResult.failure("Failed to push certificate");
        }

        // 3. Set permissions
        if (!setPermissions(workspace, remotePath, "600")) {
            return new InstallResult(false, true, false, false, remotePath, "Failed to set permissions");
        }

        // 4. Verify checksum
        String localChecksum = calculateChecksum(certData);
        boolean verified = verifyChecksum(workspace, remotePath, localChecksum);

        return new InstallResult(verified, true, true, verified, remotePath, 
            verified ? null : "Checksum verification failed");
    }

    /**
     * Create directory on workspace.
     */
    public boolean createDirectory(String workspace, String path) {
        ProcessResult result = commandRunner.run(List.of(
            CODER_CLI, "ssh", workspace, "--", "mkdir", "-p", path
        ));
        if (debug) System.out.println("[DEBUG] mkdir result: " + result.exitCode());
        return result.exitCode() == 0;
    }

    /**
     * Push certificate data to workspace.
     */
    public boolean pushCertificate(String workspace, byte[] data, String remotePath) {
        String base64Data = Base64.getEncoder().encodeToString(data);
        String command = "echo '" + base64Data + "' | base64 -d > " + remotePath;

        ProcessResult result = commandRunner.run(List.of(CODER_CLI, "ssh", workspace, command));
        if (debug) {
            System.out.println("[DEBUG] Push result: " + result.exitCode());
            System.out.println("[DEBUG] Push output: " + result.output());
        }
        return result.exitCode() == 0;
    }

    /**
     * Set file permissions on workspace.
     */
    public boolean setPermissions(String workspace, String remotePath, String permissions) {
        ProcessResult result = commandRunner.run(List.of(
            CODER_CLI, "ssh", workspace, "--", "chmod", permissions, remotePath
        ));
        if (debug) System.out.println("[DEBUG] chmod result: " + result.exitCode());
        return result.exitCode() == 0;
    }

    /**
     * Verify file permissions on workspace.
     */
    public boolean verifyPermissions(String workspace, String remotePath, String expectedPermissions) {
        ProcessResult result = commandRunner.run(List.of(
            CODER_CLI, "ssh", workspace, "--", "stat", "-c", "%a", remotePath
        ));
        if (debug) System.out.println("[DEBUG] stat result: " + result.output());
        return result.exitCode() == 0 && result.output().trim().equals(expectedPermissions);
    }

    /**
     * Verify checksum of remote file.
     */
    public boolean verifyChecksum(String workspace, String remotePath, String expectedChecksum) {
        ProcessResult result = commandRunner.run(List.of(
            CODER_CLI, "ssh", workspace, "--", "sha256sum", remotePath
        ));
        
        if (result.exitCode() != 0) {
            if (debug) System.out.println("[DEBUG] Checksum command failed");
            return false;
        }

        String remoteChecksum = parseChecksum(result.output());
        boolean match = remoteChecksum != null && remoteChecksum.equalsIgnoreCase(expectedChecksum);
        
        if (debug) {
            System.out.println("[DEBUG] Local checksum:  " + expectedChecksum);
            System.out.println("[DEBUG] Remote checksum: " + remoteChecksum);
            System.out.println("[DEBUG] Match: " + match);
        }
        return match;
    }

    private String parseChecksum(String output) {
        if (output == null) return null;
        for (String line : output.split("\n")) {
            if (line.matches("^[a-fA-F0-9]{64}\\s+.*")) {
                return line.trim().split("\\s+")[0];
            }
        }
        return null;
    }

    private String calculateChecksum(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
