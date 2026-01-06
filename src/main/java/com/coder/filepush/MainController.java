package com.coder.filepush;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.io.File;
import java.util.List;

public class MainController {

    @FXML private ComboBox<String> workspaceCombo;
    @FXML private ListView<String> fileListView;
    @FXML private Label statusLabel;
    @FXML private Button pushButton;
    @FXML private TextField remotePathField;
    @FXML private CheckBox debugCheckbox;

    private final CoderCliExecutor executor = new CoderCliExecutor();
    private static final File TEST_DATA_DIR = new File("./TEST_DATA");

    @FXML
    public void initialize() {
        refreshWorkspaces();
        refreshFiles();
        remotePathField.setText("/home/coder");
    }

    @FXML
    public void refreshWorkspaces() {
        statusLabel.setText("Loading workspaces...");
        new Thread(() -> {
            List<String> workspaces = executor.listWorkspaces();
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
    public void refreshFiles() {
        fileListView.getItems().clear();
        if (TEST_DATA_DIR.exists() && TEST_DATA_DIR.isDirectory()) {
            File[] files = TEST_DATA_DIR.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile()) {
                        fileListView.getItems().add(file.getName());
                    }
                }
            }
        }
        if (fileListView.getItems().isEmpty()) {
            statusLabel.setText("No files in TEST_DATA folder");
        }
    }

    @FXML
    public void pushFiles() {
        String workspace = workspaceCombo.getValue();
        if (workspace == null || workspace.isEmpty()) {
            showAlert("No Workspace Selected", "Please select a workspace first.");
            return;
        }

        if (fileListView.getItems().isEmpty()) {
            showAlert("No Files", "No files found in TEST_DATA folder.");
            return;
        }

        String remotePath = remotePathField.getText().trim();
        if (remotePath.isEmpty()) {
            remotePath = "/home/coder";
        }

        pushButton.setDisable(true);
        statusLabel.setText("Pushing files...");

        final String finalRemotePath = remotePath;
        new Thread(() -> {
            executor.setDebug(debugCheckbox.isSelected());
            int count = executor.pushAllFiles(workspace, TEST_DATA_DIR, finalRemotePath, result -> {
                Platform.runLater(() -> {
                    String status = result.verified ? "✓" : (result.success ? "?" : "✗");
                    statusLabel.setText(status + " " + result.fileName);
                    
                    // Update list item with status - search by prefix since item may have been updated
                    for (int i = 0; i < fileListView.getItems().size(); i++) {
                        String item = fileListView.getItems().get(i);
                        if (item.equals(result.fileName) || item.startsWith(result.fileName + " ")) {
                            String newText = result.fileName + " " + (result.verified ? "[VERIFIED]" : (result.success ? "[UNVERIFIED]" : "[FAILED]"));
                            fileListView.getItems().set(i, newText);
                            break;
                        }
                    }
                });
            });
            Platform.runLater(() -> {
                pushButton.setDisable(false);
                statusLabel.setText("Verified " + count + " file(s) on " + workspace);
            });
        }).start();
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
