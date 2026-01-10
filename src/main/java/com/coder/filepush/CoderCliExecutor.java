package com.coder.filepush;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Executes Coder CLI commands to interact with workspaces.
 */
public class CoderCliExecutor {

    private static final String CODER_CLI = "coder";
    private boolean debug = false;
    private CommandRunner commandRunner = new DefaultCommandRunner();

    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    public boolean isDebug() {
        return debug;
    }

    public void setCommandRunner(CommandRunner commandRunner) {
        this.commandRunner = commandRunner;
    }

    /**
     * Check if the coder CLI is installed and accessible.
     */
    public static boolean isCoderInstalled() {
        try {
            ProcessBuilder pb = new ProcessBuilder(CODER_CLI, "--version");
            Process process = pb.start();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * List available workspaces for the current user.
     */

    /**
     * Check if the user is logged in to a valid Coder instance.
     * Returns null if logged in, or an error message if not.
     */
    public static String checkLoginStatus() {
        try {
            ProcessBuilder pb = new ProcessBuilder(CODER_CLI, "whoami");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes()).trim();
            int exitCode = process.waitFor();
            
            if (exitCode != 0) {
                return "Not logged in to Coder. Please run: coder login <url>";
            }
            return null; // logged in successfully
        } catch (Exception e) {
            return "Failed to check login status: " + e.getMessage();
        }
    }

    public List<String> listWorkspaces() {
        ProcessResult result = commandRunner.run(List.of(CODER_CLI, "list"));
        return parseWorkspaceList(result.output());
    }

    /**
     * Parse workspace list from coder list output.
     */
    public List<String> parseWorkspaceList(String output) {
        List<String> workspaces = new ArrayList<>();
        if (output == null) return workspaces;

        boolean headerPassed = false;
        for (String line : output.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("version mismatch")) continue;
            if (line.startsWith("WORKSPACE")) {
                headerPassed = true;
                continue;
            }
            if (!headerPassed || !line.contains("/")) continue;
            
            String[] parts = line.split("\s+");
            if (parts.length > 0 && parts[0].contains("/")) {
                workspaces.add(parts[0]);
            }
        }
        return workspaces;
    }

    /**
     * Push a file to a workspace using base64 encoding.
     */
    public boolean pushFile(String workspace, File localFile, String remotePath) {
        try {
            byte[] fileContent = java.nio.file.Files.readAllBytes(localFile.toPath());
            String base64Content = java.util.Base64.getEncoder().encodeToString(fileContent);
            String command = "echo '" + base64Content + "' | base64 -d > " + remotePath;

            ProcessResult result = commandRunner.run(List.of(CODER_CLI, "ssh", workspace, command));
            
            if (debug) {
                System.out.println("[DEBUG] Push output: " + result.output());
                System.out.println("[DEBUG] Push exit code: " + result.exitCode());
            }
            
            return result.exitCode() == 0;
        } catch (Exception e) {
            System.err.println("Error pushing file: " + e.getMessage());
            return false;
        }
    }

    /**
     * Verify a file exists on the remote workspace and checksum matches.
     */
    public boolean verifyFileExists(String workspace, String remotePath, String expectedChecksum) {
        ProcessResult result = commandRunner.run(List.of(CODER_CLI, "ssh", workspace, "--", "sha256sum", remotePath));
        
        if (debug) {
            System.out.println("[DEBUG] Verify output: " + result.output());
        }
        
        if (result.exitCode() != 0) {
            if (debug) System.out.println("[DEBUG] Verification failed - command failed");
            return false;
        }
        
        String remoteChecksum = parseChecksum(result.output(), remotePath);
        if (remoteChecksum == null) {
            if (debug) System.out.println("[DEBUG] Verification failed - no checksum found");
            return false;
        }
        
        boolean match = remoteChecksum.equalsIgnoreCase(expectedChecksum);
        if (debug) {
            System.out.println("[DEBUG] Local checksum:  " + expectedChecksum);
            System.out.println("[DEBUG] Remote checksum: " + remoteChecksum);
            System.out.println("[DEBUG] Match: " + match);
        }
        return match;
    }

    /**
     * Parse checksum from sha256sum output.
     */
    public String parseChecksum(String output, String filePath) {
        if (output == null) return null;
        for (String line : output.split("\n")) {
            if (line.contains(filePath) || line.matches("^[a-fA-F0-9]{64}\s+.*")) {
                return line.trim().split("\s+")[0];
            }
        }
        return null;
    }

    /**
     * Calculate SHA-256 checksum of a local file.
     */
    public String calculateChecksum(File file) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());
            byte[] hash = digest.digest(fileBytes);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            System.err.println("Error calculating checksum: " + e.getMessage());
            return null;
        }
    }

    /**
     * Calculate SHA-256 checksum of bytes.
     */
    public String calculateChecksum(byte[] data) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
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

    public static class PushResult {
        public final String fileName;
        public final boolean success;
        public final boolean verified;

        public PushResult(String fileName, boolean success, boolean verified) {
            this.fileName = fileName;
            this.success = success;
            this.verified = verified;
        }
    }

    public interface PushProgressCallback {
        void onFileComplete(PushResult result);
    }

    public int pushAllFiles(String workspace, File sourceDir, String remoteBasePath, PushProgressCallback callback) {
        int successCount = 0;
        File[] files = sourceDir.listFiles();
        if (files == null) return 0;

        for (File file : files) {
            if (file.isFile()) {
                String remotePath = remoteBasePath + "/" + file.getName();
                String localChecksum = calculateChecksum(file);
                boolean success = pushFile(workspace, file, remotePath);
                boolean verified = success && localChecksum != null && verifyFileExists(workspace, remotePath, localChecksum);
                
                if (callback != null) {
                    callback.onFileComplete(new PushResult(file.getName(), success, verified));
                }
                
                if (verified) {
                    successCount++;
                }
            }
        }
        return successCount;
    }

    public int pushAllFiles(String workspace, File sourceDir, String remoteBasePath) {
        return pushAllFiles(workspace, sourceDir, remoteBasePath, null);
    }
}
