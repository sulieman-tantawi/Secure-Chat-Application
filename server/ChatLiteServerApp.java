package com.chatlite.server;

import java.net.URL;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ChatLiteServerApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            URL fxmlLocation = getClass().getResource("/fxml/ServerConsole.fxml");
            if (fxmlLocation == null) {
                System.err.println("[CRITICAL ERROR] Cannot find ServerConsole.fxml");
                return;
            }
            
            Parent root = FXMLLoader.load(fxmlLocation);
            Scene scene = new Scene(root, 1100, 800);
            
            primaryStage.setTitle("ChatLite Server Console"); 
            primaryStage.setScene(scene);
            primaryStage.setResizable(false); 
            
            primaryStage.setOnCloseRequest(event -> {
                event.consume();
            
                javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
                alert.setTitle("Shutdown Server");
                alert.setHeaderText("WARNING: Shutting down the server!");
                alert.setContentText("All active clients will be disconnected. Are you sure?");
            
                javafx.scene.control.DialogPane dialogPane = alert.getDialogPane();
                dialogPane.setStyle("-fx-background-color: #0F172A; -fx-font-family: 'Segoe UI';");
                dialogPane.lookupAll(".label").forEach(node -> ((javafx.scene.control.Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
            
                if (alert.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL) == javafx.scene.control.ButtonType.OK) {
                    ChatLiteServer.stopServer(); 
                    System.exit(0);
                }
            });
            
            primaryStage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public void stop() throws Exception {
        System.exit(0); 
    }

    public static void main(String[] args) {
        launch(args);
    }
}