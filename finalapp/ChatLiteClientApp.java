package com.chatlite.finalapp;

import java.net.URL;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ChatLiteClientApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            URL fxmlLocation = getClass().getResource("/fxml/Login.fxml");
            if (fxmlLocation == null) {
                System.err.println("[CRITICAL ERROR] Cannot find Login.fxml");
                return;
            }
            
            Parent root = FXMLLoader.load(fxmlLocation);
            Scene scene = new Scene(root, 400, 450);
            
            primaryStage.setTitle("ChatLite - Login"); 
            primaryStage.setScene(scene);
            primaryStage.setResizable(false); 
            
            primaryStage.setOnCloseRequest(event -> System.exit(0));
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