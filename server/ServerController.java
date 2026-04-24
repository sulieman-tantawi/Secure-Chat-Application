package com.chatlite.server;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.Timer;
import java.util.TimerTask;

public class ServerController {

    @FXML private Label statusLabel, uptimeLabel;
    @FXML private javafx.scene.shape.Circle statusCircle; 
    @FXML private TextArea systemLogsArea;

    @FXML private TextField newUserNameField;
    @FXML private PasswordField newUserPassField;
    @FXML private ListView<String> existingUsersList;

    @FXML private TableView<UserSession> sessionsTable;
    @FXML private TableColumn<UserSession, String> sessionUserCol, sessionStatusCol, sessionIpCol;
    
    @FXML private TableView<UserStats> statsTable;
    @FXML private TableColumn<UserStats, String> statsUserCol;
    @FXML private TableColumn<UserStats, Integer> inboxCol, sentCol;
    @FXML private TableColumn<UserStats, String> archvSizeCol;
    
    @FXML private ComboBox<String> broadcastComboBox;
    @FXML private ComboBox<String> maxMsgSizeCombo;
    @FXML private ComboBox<String> bottomFilterCombo;
    @FXML private Button serverActionBtn; 
    
    @FXML private Label duplicateCheckLabel;
    
    private java.util.Timer uptimeTimer;  

    private ObservableList<UserSession> activeSessions = FXCollections.observableArrayList();
    private ObservableList<UserStats> userStatsList = FXCollections.observableArrayList();
    private ObservableList<String> registeredUsers = FXCollections.observableArrayList();
    private long startTime;
    private boolean isServerRunning = false; 
    private java.util.List<String> allLogsList = new java.util.ArrayList<>();

    @FXML
    public void initialize() {
        
        ChatLiteServer.loadUsers();
        registeredUsers.addAll(ChatLiteServer.registeredCredentials.keySet());

        if (duplicateCheckLabel != null) {
            try {
                javafx.scene.image.Image warningImg = new javafx.scene.image.Image(getClass().getResourceAsStream("/images/warning.png"));
                javafx.scene.image.ImageView warningView = new javafx.scene.image.ImageView(warningImg);
                warningView.setFitWidth(16); 
                warningView.setFitHeight(16);
                duplicateCheckLabel.setGraphic(warningView);
                duplicateCheckLabel.setGraphicTextGap(8);
            } catch (Exception e) {
                System.out.println("[WARN] Warning image not found! Make sure 'warning.png' is in src/main/resources/images/");
            }
        }

        Platform.runLater(() -> {
            if (statusLabel != null && statusLabel.getScene() != null) {
                javafx.stage.Stage stage = (javafx.stage.Stage) statusLabel.getScene().getWindow();
                stage.setOnCloseRequest(event -> {
                    event.consume();
                    
                    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                    alert.setTitle("Shutdown Server");
                    alert.setHeaderText("WARNING: Shutting down the server!");
                    alert.setContentText("All active clients will be disconnected. Are you sure?");
                    
                    DialogPane dialogPane = alert.getDialogPane();
                    dialogPane.setStyle("-fx-background-color: #0F172A; -fx-font-family: 'Segoe UI';");
                    dialogPane.lookupAll(".label").forEach(node -> ((Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
                    
                    if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                        ChatLiteServer.stopServer(); 
                        System.exit(0);
                    }
                });
            }
        });

        sessionUserCol.setCellValueFactory(d -> d.getValue().usernameProperty());
        sessionStatusCol.setCellValueFactory(d -> d.getValue().statusProperty());
        sessionIpCol.setCellValueFactory(d -> d.getValue().ipAddressProperty());
        sessionsTable.setItems(activeSessions);
        
        sessionsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        formatTableColumn(sessionUserCol);
        formatTableColumn(sessionStatusCol);
        formatTableColumn(sessionIpCol);

        statsUserCol.setCellValueFactory(d -> d.getValue().usernameProperty());
        inboxCol.setCellValueFactory(d -> d.getValue().inboxProperty().asObject());
        sentCol.setCellValueFactory(d -> d.getValue().sentProperty().asObject());
        
        if (archvSizeCol != null) {
            archvSizeCol.setCellValueFactory(d -> {
                UserStats stats = d.getValue();
                return javafx.beans.binding.Bindings.createStringBinding(() -> {
                    int totalMsgs = stats.inboxProperty().get() + stats.sentProperty().get();
                    if (totalMsgs == 0) return "0 KB";
                    double sizeInKB = (totalMsgs * 256.0) / 1024.0;
                    return String.format("%.1f KB", sizeInKB);
                }, stats.inboxProperty(), stats.sentProperty()); 
            });
        }
        statsTable.setItems(userStatsList);
        
        statsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        formatTableColumn(statsUserCol);
        formatTableColumn(inboxCol);
        formatTableColumn(sentCol);
        formatTableColumn(archvSizeCol);
        
        statsUserCol.setMinWidth(70); 
        inboxCol.setMinWidth(65);      
        sentCol.setMinWidth(65);       
        archvSizeCol.setMinWidth(85);  

        existingUsersList.setItems(registeredUsers);
        
        if (broadcastComboBox != null) {
            broadcastComboBox.getItems().addAll(
                "Please follow the chat rules.",
                "Server maintenance in 5 minutes.",
                "Welcome to the server!",
                "Custom Message..."
            );
            broadcastComboBox.setOnAction(event -> {
                String selected = broadcastComboBox.getValue();
                if (selected != null && !selected.isEmpty()) {
                    if (selected.equals("Custom Message...")) {
                        showCustomBroadcastDialog(); 
                    } else {
                        sendBroadcastToAll(selected); 
                    }
                    Platform.runLater(() -> broadcastComboBox.getSelectionModel().clearSelection());
                }
            });
        }
        
        if (maxMsgSizeCombo != null) {
            maxMsgSizeCombo.getItems().addAll("16 KB", "32 KB", "64 KB", "128 KB");
            maxMsgSizeCombo.getSelectionModel().select("64 KB"); 
        }
        
        if (bottomFilterCombo != null) {
            bottomFilterCombo.getItems().clear();
            bottomFilterCombo.getItems().addAll("Filter: All", "Filter: Warnings & Errors", "Filter: System Only");
            bottomFilterCombo.getSelectionModel().selectFirst();
            bottomFilterCombo.setOnAction(event -> updateLogView());
        }
        
        log("[SYSTEM] Server Interface Ready.");
    }

    @FXML
    private void addUserBtnClicked() {
        String user = newUserNameField.getText().trim();
        String pass = newUserPassField.getText().trim();
        if (!user.isEmpty() && !pass.isEmpty()) {
            if (!registeredUsers.contains(user)) {
                registeredUsers.add(user);
                ChatLiteServer.registeredCredentials.put(user, pass); 
                ChatLiteServer.saveUsers(); 
                log("[INFO] New user created & saved: " + user);
                newUserNameField.clear(); newUserPassField.clear();
            } else {
                log("[WARN] User already exists!");
            }
        }
    }

    @FXML
    private void deleteUserBtnClicked() {
        String selected = existingUsersList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            registeredUsers.remove(selected);
            ChatLiteServer.registeredCredentials.remove(selected); 
            ChatLiteServer.saveUsers(); 
            log("[INFO] User deleted from database: " + selected);
        }
    }

    private void startUptimeCounter() {
        if (uptimeTimer != null) uptimeTimer.cancel();
        startTime = System.currentTimeMillis();
        uptimeTimer = new java.util.Timer(true);
        uptimeTimer.scheduleAtFixedRate(new java.util.TimerTask() {
            @Override
            public void run() {
                long elapsed = System.currentTimeMillis() - startTime;
                long s = (elapsed / 1000) % 60, m = (elapsed / (1000 * 60)) % 60, h = (elapsed / (1000 * 60 * 60));
                Platform.runLater(() -> {
                    if (uptimeLabel != null) uptimeLabel.setText(String.format("| Uptime: %02d:%02d:%02d", h, m, s));
                });
            }
        }, 0, 1000);
    }

    public void log(String message) {
        Platform.runLater(() -> {
            allLogsList.add(message);
            updateLogView(); 
        });
    }

    private void updateLogView() {
        if (systemLogsArea == null) return;
        systemLogsArea.clear(); 
        String filter = (bottomFilterCombo != null && bottomFilterCombo.getValue() != null) 
                        ? bottomFilterCombo.getValue() : "Filter: All";

        for (String msg : allLogsList) {
            boolean show = true;
            if (filter.equals("Filter: Warnings & Errors") && !msg.contains("[WARN]") && !msg.contains("[ERROR]")) show = false;
            else if (filter.equals("Filter: System Only") && !msg.contains("[SYSTEM]")) show = false;
            
            if (show) systemLogsArea.appendText(msg + "\n");
        }
    }

    public void handleUserJoin(UserSession session) {
        Platform.runLater(() -> {
            activeSessions.add(session);
            boolean exists = false;
            for(UserStats st : userStatsList) {
                if(st.usernameProperty().get().equals(session.usernameProperty().get())) {
                    exists = true; break;
                }
            }
            if(!exists) userStatsList.add(new UserStats(session.usernameProperty().get()));
        });
    }

    @FXML
    private void startServerBtnClicked() {
        if (!isServerRunning) {
            statusLabel.setText("ONLINE");
            statusLabel.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
            if (statusCircle != null) statusCircle.setFill(javafx.scene.paint.Color.LIMEGREEN);

            if (serverActionBtn != null) {
                serverActionBtn.setText("Stop Server");
                serverActionBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
            }

            startUptimeCounter();
            ChatLiteServer.uiLogger = this::log;
            ChatLiteServer.onUserJoined = this::handleUserJoin;
            ChatLiteServer.onUserLeft = (usernameStr) -> {
                Platform.runLater(() -> {
                    UserSession toRemove = null;
                    for (UserSession session : activeSessions) {
                        if (session.usernameProperty().get().equals(usernameStr)) { toRemove = session; break; }
                    }
                    if (toRemove != null) {
                        activeSessions.remove(toRemove); sessionsTable.refresh();
                    }
                });
            };
            ChatLiteServer.onUserStatusChanged = (usernameStr, newStatus) -> {
                Platform.runLater(() -> {
                    for (UserSession session : activeSessions) {
                        if (session.usernameProperty().get().equals(usernameStr)) {
                            session.statusProperty().set(newStatus); sessionsTable.refresh(); break;
                        }
                    }
                });
            };
            ChatLiteServer.onMessageSent = (sender, receiver) -> {
                Platform.runLater(() -> {
                    for (UserStats s : userStatsList) {
                        if (s.usernameProperty().get().equals(sender)) s.incrementSent();
                        if (receiver != null && s.usernameProperty().get().equals(receiver)) s.incrementInbox();
                    }
                 });
            };

            new Thread(() -> ChatLiteServer.main(null)).start();
            isServerRunning = true;
            log("[SYSTEM] Server Started on Port 5000.");
            
        } else {
            statusLabel.setText("OFFLINE");
            statusLabel.setStyle("-fx-text-fill: gray; -fx-font-weight: bold;");
            if (statusCircle != null) statusCircle.setFill(javafx.scene.paint.Color.GRAY);

            if (serverActionBtn != null) {
                serverActionBtn.setText("Start Server");
                serverActionBtn.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
            }

            if (uptimeTimer != null) uptimeTimer.cancel();
            if (uptimeLabel != null) uptimeLabel.setText("| Uptime: 00:00:00");

            activeSessions.clear(); sessionsTable.refresh();
            ChatLiteServer.stopServer();
            isServerRunning = false;
            log("[SYSTEM] Server Stopped by Administrator.");
        }
    }
    
    @FXML
    private void kickUserBtnClicked() {
        UserSession selectedUser = sessionsTable.getSelectionModel().getSelectedItem();
        if (selectedUser != null) {
            String username = selectedUser.usernameProperty().get();
            com.chatlite.server.ClientHandler handler = ChatLiteServer.activeUsers.get(username);
            if (handler != null) {
                handler.sendMessage("KICKED|You have been kicked by Admin");
                handler.closeConnection(); 
            }
            log("[SYSTEM] Kicked user: " + username);
        } else {
            log("[WARN] Please select a user to kick.");
        }
    }

    @FXML
    private void clearLogsBtnClicked() {
        allLogsList.clear();
        if (systemLogsArea != null) systemLogsArea.clear();
        log("[SYSTEM] Logs cleared by Administrator.");
    }

    @FXML
    private void saveLogsBtnClicked() {
        if (systemLogsArea == null || systemLogsArea.getText().isEmpty()) return;
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Save System Logs");
        fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Text Files", "*.txt"));
        java.io.File file = fileChooser.showSaveDialog(systemLogsArea.getScene().getWindow());
        
        if (file != null) {
            try {
                java.nio.file.Files.writeString(file.toPath(), systemLogsArea.getText());
                log("[INFO] Logs successfully saved to: " + file.getName());
            } catch (java.io.IOException e) {
                log("[ERROR] Could not save logs!");
            }
        }
    }
    
    @FXML
    private void resetPasswordBtnClicked() {
        String selectedUser = existingUsersList.getSelectionModel().getSelectedItem();
        if (selectedUser != null) {
            javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog();
            dialog.setTitle("Reset Password");
            dialog.setHeaderText("Reset password for user: " + selectedUser);
            dialog.setContentText("Enter new password:");

            dialog.showAndWait().ifPresent(newPass -> {
                if (!newPass.trim().isEmpty()) {
                    ChatLiteServer.registeredCredentials.put(selectedUser, newPass.trim());
                    ChatLiteServer.saveUsers(); 
                    log("[INFO] Password reset successful & saved for user: " + selectedUser);
                }
            });
        } else {
            log("[WARN] Please select a user from the Existing Users list first.");
        }
    }

    @FXML
    private void sendBroadcastBtnClicked() {
        javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog();
        dialog.setTitle("System Broadcast");
        dialog.setHeaderText("Send an announcement to ALL online users");
        dialog.setContentText("Message:");

        dialog.showAndWait().ifPresent(msg -> {
            if (!msg.trim().isEmpty()) sendBroadcastToAll(msg.trim());
        });
    }
    
    private void sendBroadcastToAll(String msg) {
        String announcement = "[SERVER]: " + msg;
        for (ClientHandler client : ChatLiteServer.activeUsers.values()) {
            client.sendMessage("PM_RECV SYSTEM " + announcement);
        }
        log("[BROADCAST] " + announcement);
    }

    private void showCustomBroadcastDialog() {
        javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog();
        dialog.setTitle("System Broadcast");
        dialog.setHeaderText("Send custom announcement to ALL online users");
        dialog.setContentText("Message:");

        dialog.showAndWait().ifPresent(msg -> {
            if (!msg.trim().isEmpty()) sendBroadcastToAll(msg.trim());
        });
    }
    
    @FXML
    private void forceCleanupBtnClicked() {
        for (UserStats stats : userStatsList) {
            stats.inboxProperty().set(0); stats.sentProperty().set(0);
        }
        log("[SYSTEM] Administrator forced mailbox cleanup (Archive > 30 days).");
    }

    @FXML
    private void applySettingsBtnClicked() {
        String size = (maxMsgSizeCombo != null && maxMsgSizeCombo.getValue() != null) 
                      ? maxMsgSizeCombo.getValue() : "64 KB";
        log("[SYSTEM] Administrator applied new settings -> Max Message Size: " + size);
    }
    
    private <S, T> void formatTableColumn(TableColumn<S, T> col) {
        col.setResizable(false); 
        try { col.setReorderable(false); } catch(Exception e) {} 
        
        col.setCellFactory(tc -> {
            TableCell<S, T> cell = new TableCell<>() {
                private javafx.scene.control.Label label = new javafx.scene.control.Label();
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setGraphic(null);
                    } else {
                        label.setText(item.toString());
                        label.setWrapText(true); 
                        label.setAlignment(javafx.geometry.Pos.CENTER); 
                        label.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
                        label.prefWidthProperty().bind(col.widthProperty().subtract(10));
                        label.setStyle("-fx-text-fill: #E4EBEE;"); 
                        
                        setGraphic(label);
                        setAlignment(javafx.geometry.Pos.CENTER); 
                    }
                }
            };
            return cell;
        });
    }
}