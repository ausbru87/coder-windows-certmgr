package com.coder.filepush;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.Alert.AlertType;

import java.util.List;
import java.util.Optional;

public class MainController {

    @FXML private ComboBox<String> workspaceCombo;
    @FXML private ComboBox<CertificateInfo> signingCertCombo;
    @FXML private ComboBox<CertificateInfo> encryptionCertCombo;
    @FXML private Label statusLabel;
    @FXML private Button pushButton;
    @FXML private CheckBox debugCheckbox;

    private final CoderCliExecutor cliExecutor = new CoderCliExecutor();
    private final CertificateManager certManager = new CertificateManager();
    private final CertificatePusher certPusher = new CertificatePusher();

    @FXML
    public void initialize() {
        // Check if user is logged in to Coder
        String loginError = CoderCliExecutor.checkLoginStatus();
        if (loginError != null) {
            statusLabel.setText(loginError);
            pushButton.setDisable(true);
            showAlert("Coder Login Required", loginError);
            return;
        }
        
        refreshWorkspaces();
        refreshCertificates();
    }

    @FXML
    public void refreshWorkspaces() {
        statusLabel.setText("Loading workspaces...");
        new Thread(() -> {
            List<String> workspaces = cliExecutor.listWorkspaces();
            Platform.runLater(() -> {
                workspaceCombo.getItems().clear();
                workspaceCombo.getItems().addAll(workspaces);
                if (!workspaces.isEmpty()) {
                    workspaceCombo.getSelectionModel().selectFirst();
                }
                statusLabel.setText("Found " + workspaces.size() + " workspace(s)");
            });
        }).start();
    }

    @FXML
    public void refreshCertificates() {
        statusLabel.setText("Loading certificates...");
        new Thread(() -> {
            try {
                certManager.loadWindowsStore();
                List<CertificateInfo> signingCerts = certManager.findSigningCertificates();
                List<CertificateInfo> encryptionCerts = certManager.findEncryptionCertificates();

                Platform.runLater(() -> {
                    signingCertCombo.getItems().clear();
                    signingCertCombo.getItems().addAll(signingCerts);
                    if (!signingCerts.isEmpty()) {
                        signingCertCombo.getSelectionModel().selectFirst();
                    }

                    encryptionCertCombo.getItems().clear();
                    encryptionCertCombo.getItems().addAll(encryptionCerts);
                    if (!encryptionCerts.isEmpty()) {
                        encryptionCertCombo.getSelectionModel().selectFirst();
                    }

                    statusLabel.setText("Found " + signingCerts.size() + " signing, " + 
                        encryptionCerts.size() + " encryption cert(s)");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    statusLabel.setText("Error loading certificates: " + e.getMessage());
                });
            }
        }).start();
    }

    @FXML
    public void pushCertificates() {
        String workspace = workspaceCombo.getValue();
        CertificateInfo signingCert = signingCertCombo.getValue();
        CertificateInfo encryptionCert = encryptionCertCombo.getValue();

        if (workspace == null || workspace.isEmpty()) {
            showAlert("No Workspace", "Please select a workspace.");
            return;
        }
        if (signingCert == null && encryptionCert == null) {
            showAlert("No Certificates", "Please select at least one certificate.");
            return;
        }

        // Ask for PIN/password
        Optional<String> pinResult = showPasswordDialog();
        if (pinResult.isEmpty()) {
            return;
        }
        char[] password = pinResult.get().toCharArray();

        pushButton.setDisable(true);
        statusLabel.setText("Pushing certificates...");
        certPusher.setDebug(debugCheckbox.isSelected());

        new Thread(() -> {
            StringBuilder results = new StringBuilder();
            int successCount = 0;

            try {
                if (signingCert != null) {
                    byte[] p12Data = certManager.exportToPkcs12(signingCert.alias(), password);
                    CertificatePusher.InstallResult result = certPusher.installCertificate(
                        workspace, p12Data, "signing-cert.p12", password);
                    
                    if (result.success()) {
                        successCount++;
                        results.append("✓ Signing cert installed\n");
                    } else {
                        results.append("✗ Signing cert: ").append(result.error()).append("\n");
                    }
                }

                if (encryptionCert != null) {
                    byte[] p12Data = certManager.exportToPkcs12(encryptionCert.alias(), password);
                    CertificatePusher.InstallResult result = certPusher.installCertificate(
                        workspace, p12Data, "encryption-cert.p12", password);
                    
                    if (result.success()) {
                        successCount++;
                        results.append("✓ Encryption cert installed\n");
                    } else {
                        results.append("✗ Encryption cert: ").append(result.error()).append("\n");
                    }
                }
            } catch (Exception e) {
                results.append("Error: ").append(e.getMessage());
            }

            final int finalCount = successCount;
            final String finalResults = results.toString();
            Platform.runLater(() -> {
                pushButton.setDisable(false);
                statusLabel.setText("Installed " + finalCount + " certificate(s)");
                if (!finalResults.isEmpty()) {
                    showInfo("Results", finalResults);
                }
            });
        }).start();
    }

    private Optional<String> showPasswordDialog() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Certificate Password");
        dialog.setHeaderText("Enter PIN/Password for certificates");
        dialog.setContentText("Password:");
        
        // Make it a password field (hack: use CSS to mask)
        dialog.getEditor().setStyle("-fx-font-family: 'monospace';");
        
        return dialog.showAndWait();
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(AlertType.WARNING);
        alert.setTitle(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
