package com.chatlite.finalapp;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.PasswordField;
import javafx.application.Platform;

public class LoginController {

    @FXML private TextField hostField;
    @FXML private TextField portField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    @FXML
    private void connectBtnClicked() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        String username = usernameField.getText().trim();
        String password = (passwordField != null) ? passwordField.getText().trim() : ""; 

        if (host.isEmpty() || portText.isEmpty() || username.isEmpty() || password.isEmpty()) {
            errorLabel.setStyle("-fx-text-fill: red;");
            errorLabel.setText("Error: All fields are required!");
            return;
        }

        try {
            int port = Integer.parseInt(portText);
            ChatClient client = new ChatClient();
            String authResult = client.connect(host, port, username, password);

            if (authResult.equals("SUCCESS")) {
                Platform.runLater(() -> {
                    try {
                        javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(getClass().getResource("/fxml/ChatRoom_Final.fxml"));
                        javafx.scene.Parent root = loader.load();

                        ChatRoomController chatController = loader.getController();
                        chatController.setClient(client);

                        javafx.stage.Stage chatStage = new javafx.stage.Stage();
                        chatStage.setScene(new javafx.scene.Scene(root));
                        chatStage.setTitle("ChatLite Client - [" + username + "]");

                        chatStage.setOnCloseRequest(event -> {
                            if (client != null) client.disconnect();
                            System.exit(0);
                        });

                        javafx.stage.Stage loginStage = (javafx.stage.Stage) hostField.getScene().getWindow();
                        loginStage.close();

                        chatStage.show();
                        chatStage.centerOnScreen();

                    } catch (Exception e) {
                        e.printStackTrace();
                        errorLabel.setStyle("-fx-text-fill: red;");
                        errorLabel.setText("Error loading chat room GUI.");
                    }
                });
            } else {
                errorLabel.setStyle("-fx-text-fill: red;");
                errorLabel.setText(authResult);
            }
        } catch (NumberFormatException e) {
            errorLabel.setStyle("-fx-text-fill: red;");
            errorLabel.setText("Error: Port must be a number!");
        }
    }
}