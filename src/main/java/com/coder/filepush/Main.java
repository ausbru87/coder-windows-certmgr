package com.coder.filepush;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * JavaFX application entry point.
 * Checks for Coder CLI availability before launching the main UI.
 */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Check if coder CLI is available
        if (!CoderCliExecutor.isCoderInstalled()) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Coder CLI Not Found");
            alert.setHeaderText("Coder CLI is not installed");
            alert.setContentText("Please install the Coder CLI and ensure it is in your PATH.\n\nDownload from: https://coder.com/docs/cli");
            alert.showAndWait();
            System.exit(1);
        }

        Parent root = FXMLLoader.load(getClass().getResource("/main.fxml"));
        primaryStage.setTitle("Coder File Push");
        primaryStage.setScene(new Scene(root, 450, 400));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
