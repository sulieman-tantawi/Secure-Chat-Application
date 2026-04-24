package com.chatlite.finalapp;

import com.chatlite.shared.ChatProtocol;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ChatRoomController {

    @FXML private TableView<ChatMessage> chatTable;
    @FXML private TableColumn<ChatMessage, String> msgUserCol, msgContentCol, msgTimeCol;
    @FXML private ListView<String> roomsList;
    @FXML private ListView<String> onlineUsersList; 
    
    private ObservableList<String> onlineUsersObservable = FXCollections.observableArrayList();
    
    @FXML private TextField mainMsgInput, searchField;
    @FXML private ComboBox<String> privateUserCombo;
    @FXML private TextArea privateMsgInput;
    @FXML private Label connectionInfoLabel, clientUptimeLabel, statusBar;
    @FXML private RadioButton statusActive, statusBusy, statusAway;

    private javafx.collections.transformation.FilteredList<ChatMessage> filteredData;
    private java.util.Map<String, ObservableList<ChatMessage>> roomMessagesStore = new java.util.HashMap<>();
    private java.util.Map<String, Integer> unreadCounts = new java.util.HashMap<>();
    
    private ChatClient client;
    private String currentRoom = "";
    private long startTime;
    
    private long lastPublicTyping = 0;
    private long lastPrivateTyping = 0;

    @FXML
    public void initialize() {
        msgUserCol.setCellValueFactory(cellData -> cellData.getValue().userProperty());
        msgContentCol.setCellValueFactory(cellData -> cellData.getValue().messageProperty());
        msgTimeCol.setCellValueFactory(cellData -> cellData.getValue().timeProperty());
        
        chatTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        msgUserCol.setMaxWidth(130); msgUserCol.setMinWidth(90);
        msgTimeCol.setMaxWidth(130); msgTimeCol.setMinWidth(90);
        
        formatTableColumn(msgUserCol);
        formatTableColumn(msgContentCol);
        formatTableColumn(msgTimeCol);

        setupComboBoxFactory();

        mainMsgInput.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.isEmpty() && !currentRoom.isEmpty() && client != null) {
                long now = System.currentTimeMillis();
                if (now - lastPublicTyping > 2000) { 
                    client.sendTypingStatus(currentRoom, false);
                    lastPublicTyping = now;
                }
            }
        });

        privateMsgInput.textProperty().addListener((obs, oldVal, newVal) -> {
            String targetCombo = privateUserCombo.getValue();
            if (!newVal.isEmpty() && targetCombo != null && client != null) {
                long now = System.currentTimeMillis();
                if (now - lastPrivateTyping > 2000) {
                    String targetUser = targetCombo.split(" ")[0];
                    client.sendTypingStatus(targetUser, true);
                    lastPrivateTyping = now;
                }
            }
        });

        if (onlineUsersList != null) {
            onlineUsersList.setItems(onlineUsersObservable);
            onlineUsersList.setCellFactory(lv -> new ListCell<String>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null); setGraphic(null);
                    } else if (item.equals("--- Online Users ---")) {
                        setText(item); setGraphic(null);
                    } else {
                        javafx.scene.shape.Circle statusDot = new javafx.scene.shape.Circle(5); 
                        if (item.contains("(Active)") || item.contains("(Online)")) {
                            statusDot.setFill(javafx.scene.paint.Color.LIGHTGREEN); 
                            statusDot.setStroke(javafx.scene.paint.Color.DARKGREEN); 
                        } else if (item.contains("(Busy)")) {
                            statusDot.setFill(javafx.scene.paint.Color.MOCCASIN); 
                            statusDot.setStroke(javafx.scene.paint.Color.DARKGOLDENROD);
                        } else if (item.contains("(Away)") || item.contains("(Idle)")) {
                            statusDot.setFill(javafx.scene.paint.Color.LIGHTGRAY); 
                            statusDot.setStroke(javafx.scene.paint.Color.DARKGRAY);
                        } else {
                            statusDot.setFill(javafx.scene.paint.Color.LIGHTGREEN);
                            statusDot.setStroke(javafx.scene.paint.Color.DARKGREEN);
                        }
                        javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(8); 
                        box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                        box.getChildren().addAll(statusDot, new javafx.scene.control.Label(item));
                        setText(null); setGraphic(box); 
                    }
                }
            });
            onlineUsersObservable.add("--- Online Users ---");
        }

        roomsList.setCellFactory(lv -> new ListCell<String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null); setStyle("");
                } else {
                    int count = unreadCounts.getOrDefault(item, 0);
                    if (count > 0) {
                        setText(item + " (" + count + ")");
                        setStyle("-fx-font-weight: bold; -fx-text-fill: red;");
                    } else {
                        setText(item);
                        setStyle("-fx-font-weight: normal; -fx-text-fill: #E4EBEE;");
                    }
                }
            }
        });

        roomsList.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(currentRoom)) {
                currentRoom = newVal;
                client.joinRoom(newVal);
                roomMessagesStore.putIfAbsent(currentRoom, FXCollections.observableArrayList());
                unreadCounts.put(currentRoom, 0);
                roomsList.refresh();
                
                filteredData = new javafx.collections.transformation.FilteredList<>(roomMessagesStore.get(currentRoom), p -> true);
                
                javafx.collections.transformation.SortedList<ChatMessage> sortedData = new javafx.collections.transformation.SortedList<>(filteredData, (m1, m2) -> {
    
                boolean isM1Welcome = m1.getMessage().startsWith("--- Welcome");
                boolean isM2Welcome = m2.getMessage().startsWith("--- Welcome");
    
                if (isM1Welcome && !isM2Welcome) return -1;
                if (!isM1Welcome && isM2Welcome) return 1;
                if (isM1Welcome && isM2Welcome) return 0;

                if (m1.getRawDateTime() != null && m2.getRawDateTime() != null) {
                int timeCompare = m1.getRawDateTime().compareTo(m2.getRawDateTime());
        
                if (timeCompare == 0) {
                    ObservableList<ChatMessage> baseList = roomMessagesStore.get(currentRoom);
                    return Integer.compare(baseList.indexOf(m1), baseList.indexOf(m2));
                }
        
                return timeCompare;
            }
            return 0;
          });
                
                chatTable.setItems(sortedData); 
                if (searchField != null) searchField.clear(); 
                
                updateSystemLog("Joined room: " + newVal); 
                
                if (roomMessagesStore.get(currentRoom).isEmpty()) {
                    addMessageToTable("SYSTEM", "--- Welcome to " + newVal + " ---", currentRoom, null);
                }
            }
        });
        
        if (searchField != null) {
            searchField.textProperty().addListener((observable, oldValue, newValue) -> {
                if (filteredData != null) {
                    filteredData.setPredicate(message -> {
                        if (newValue == null || newValue.isEmpty()) return true;
                        String lowerCaseFilter = newValue.toLowerCase();
                        return message.getUser().toLowerCase().contains(lowerCaseFilter) || 
                               message.getMessage().toLowerCase().contains(lowerCaseFilter);
                    });
                }
            });
        }

        ToggleGroup statusGroup = new ToggleGroup();
        if (statusActive != null && statusBusy != null && statusAway != null) {
            statusActive.setToggleGroup(statusGroup);
            statusBusy.setToggleGroup(statusGroup);
            statusAway.setToggleGroup(statusGroup);
            statusActive.setSelected(true);
            
            statusGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (client != null) {
                    if (newVal == statusActive) {
                        client.sendStatusUpdate("Active"); updateTopBarStatus("Active");
                    } else if (newVal == statusBusy) {
                        client.sendStatusUpdate("Busy"); updateTopBarStatus("Busy");
                    } else if (newVal == statusAway) {
                        client.sendStatusUpdate("Away"); updateTopBarStatus("Away");
                    }
                    refreshUsersBtnClicked(); 
                }
            });
        }
        startClientUptime();
    }

    private void setupComboBoxFactory() {
        privateUserCombo.setCellFactory(lv -> new ListCell<String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) setText(null);
                else { setText(item); setStyle("-fx-text-fill: #E4EBEE;"); }
            }
        });
        privateUserCombo.setButtonCell(new ListCell<String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) setText(null);
                else { setText(item); setStyle("-fx-text-fill: #E4EBEE;"); }
            }
        });
    }

    public void setClient(ChatClient client) {
        this.client = client;
        updateTopBarStatus("Active"); 
        
        Platform.runLater(() -> {
            if (onlineUsersList != null && onlineUsersList.getScene() != null) {
                javafx.stage.Stage stage = (javafx.stage.Stage) onlineUsersList.getScene().getWindow();
                stage.setTitle("ChatLite - ACTIVE SESSION [" + client.getUsername() + "]");
                stage.setOnCloseRequest(event -> {
                event.consume(); 
    
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Exit ChatLite");
                alert.setHeaderText("Are you sure you want to disconnect and exit?");
                alert.setContentText("Press OK to close the application.");
    
                DialogPane dialogPane = alert.getDialogPane();
                dialogPane.setStyle("-fx-background-color: #1E293B; -fx-font-family: 'Segoe UI'; -fx-text-fill: white;");
                dialogPane.lookupAll(".label").forEach(node -> ((Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
    
                if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                    if (client != null) client.disconnect();
                         System.exit(0);
                    }
                });
            }
        });

        client.setMessageListener(msg -> Platform.runLater(() -> processIncomingMessage(msg)));
        client.requestRoomsList();
        client.requestUsersList();
        updateSystemLog("Connected to server"); 
    }

    private void updateTopBarStatus(String status) {
        Platform.runLater(() -> {
            if (connectionInfoLabel != null) {
                connectionInfoLabel.setText("CONNECTED AS: " + client.getUsername() + " (" + status + ")");
                if (status.equals("Active")) connectionInfoLabel.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
                else if (status.equals("Busy")) connectionInfoLabel.setStyle("-fx-text-fill: #D2691E; -fx-font-weight: bold;"); 
                else connectionInfoLabel.setStyle("-fx-text-fill: gray; -fx-font-weight: bold;");
            }
        });
    }

    private void playMessageSound() {
        try {
            java.net.URL soundURL = getClass().getResource("/sounds/notification.wav");
            if (soundURL != null) {
                javax.sound.sampled.AudioInputStream audioIn = javax.sound.sampled.AudioSystem.getAudioInputStream(soundURL);
                javax.sound.sampled.Clip clip = javax.sound.sampled.AudioSystem.getClip();
                clip.open(audioIn); clip.start();
            }
        } catch (Exception e) {
            System.out.println("[ERROR] Could not play sound: " + e.getMessage());
        }
    }

    private void playMentionSound() {
        try {
            java.net.URL soundURL = getClass().getResource("/sounds/mention.wav");
            if (soundURL != null) {
                javax.sound.sampled.AudioInputStream audioIn = javax.sound.sampled.AudioSystem.getAudioInputStream(soundURL);
                javax.sound.sampled.Clip clip = javax.sound.sampled.AudioSystem.getClip();
                clip.open(audioIn); clip.start();
            } else {
                playMessageSound();
            }
        } catch (Exception e) {
            System.out.println("[ERROR] Could not play mention sound: " + e.getMessage());
        }
    }

    private void showTrayNotification(String title, String message) {
        if (java.awt.SystemTray.isSupported()) {
            java.awt.EventQueue.invokeLater(() -> {
                try {
                    java.awt.SystemTray tray = java.awt.SystemTray.getSystemTray();
                    java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    java.awt.TrayIcon trayIcon = new java.awt.TrayIcon(image, "ChatLite");
                    trayIcon.setImageAutoSize(true);
                    tray.add(trayIcon);
                    trayIcon.displayMessage(title, message, java.awt.TrayIcon.MessageType.INFO);
                    
                    new java.util.Timer().schedule(new java.util.TimerTask() {
                        @Override public void run() { tray.remove(trayIcon); }
                    }, 5000);
                } catch (Exception e) {
                    System.out.println("[WARN] System Tray notification failed.");
                }
            });
        }
    }

    private String convertEmojis(String text) {
        return text.replace(":)", "😊")
                   .replace(":(", "😔")
                   .replace("<3", "❤️")
                   .replace(":D", "😁")
                   .replace(";)", "😉")
                   .replace("xD", "😆")
                   .replace("(y)", "👍")
                   .replace(":P", "😛");
    }

    private String formatRelativeTime(String timestampStr) {
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_hh:mm_a");
            LocalDateTime msgDateTime = LocalDateTime.parse(timestampStr, formatter);
            LocalDate msgDate = msgDateTime.toLocalDate();
            LocalDate today = LocalDate.now();
            
            DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("hh:mm a");
            String timePart = msgDateTime.format(timeFormatter);

            if (msgDate.equals(today)) {
                return timePart;
            } else if (msgDate.equals(today.minusDays(1))) {
                return "Yesterday " + timePart;
            } else {
                DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                return msgDateTime.format(dateFormatter) + " " + timePart;
            }
        } catch (Exception e) {
            return timestampStr.replace("_", " "); 
        }
    }

    private void processIncomingMessage(String message) {
        if (message.startsWith("ROOM_MSG ")) {
            String[] parts = message.split(" ", 5);
            if (parts.length >= 5) {
                String targetRoom = parts[1];
                String sender = parts[2];
                String timeStr = parts[3];
                String msgContent = parts[4];

                if (!sender.equals(client.getUsername())) {
                    boolean isMention = msgContent.contains("@all") || msgContent.contains("@" + client.getUsername());
                    
                    if (isMention) {
                        playMentionSound();
                        showTrayNotification("📢 Mention in " + targetRoom, sender + ": " + msgContent);
                    } else {
                        playMessageSound();
                        if (!targetRoom.equals(currentRoom)) {
                            showTrayNotification(sender + " (" + targetRoom + ")", msgContent);
                        }
                    }

                    if (!targetRoom.equals(currentRoom) && roomMessagesStore.containsKey(targetRoom)) {
                        unreadCounts.put(targetRoom, unreadCounts.getOrDefault(targetRoom, 0) + 1);
                        roomsList.refresh(); 
                    }
                }
                addMessageToTable(sender, msgContent, targetRoom, timeStr);
            }
        } else if (message.startsWith("PM_RECV ")) {
            String[] parts = message.split(" ", 5);
            if (parts.length >= 5) {
                String sender = parts[1];
                String target = parts[2];
                String timeStr = parts[3];
                String msgContent = parts[4];
                
                if (timeStr.equals("[Auto-Reply]:")) {
                    msgContent = "[Auto-Reply]: " + msgContent;
                    timeStr = null;
                }

                String displayUser;
                if (sender.equals(client.getUsername())) {
                    displayUser = "To " + target;
                } else {
                    displayUser = "[PM] " + sender;
                    playMessageSound(); 
                    showTrayNotification(sender + " [Private]", msgContent);
                }

                String displayRoom = currentRoom.isEmpty() ? "General" : currentRoom;
                addMessageToTable(displayUser, msgContent, displayRoom, timeStr);
            }
        } else if (message.startsWith("TYPING_RECV ")) {
            String[] parts = message.split(" ", 4);
            if (parts.length >= 4) {
                String type = parts[1];
                String target = parts[2];
                String sender = parts[3];
                
                if (!sender.equals(client.getUsername())) {
                    boolean showTyping = false;
                    if (type.equals("ROOM") && target.equals(currentRoom)) showTyping = true;
                    if (type.equals("PM")) showTyping = true; 

                    if (showTyping) {
                        String typingMsg = sender + " is typing...";
                        Platform.runLater(() -> statusBar.setText(typingMsg));
                        new java.util.Timer().schedule(new java.util.TimerTask() {
                            @Override public void run() {
                                Platform.runLater(() -> {
                                    if (statusBar.getText().equals(typingMsg)) statusBar.setText("System Log...");
                                });
                            }
                        }, 2000);
                    }
                }
            }
        } else if (message.startsWith(ChatProtocol.RES_ROOM_ITEM)) {
            String r = message.split(ChatProtocol.SEPARATOR)[1];
            if (!roomsList.getItems().contains(r)) {
                roomsList.getItems().add(r);
                if (currentRoom.isEmpty()) roomsList.getSelectionModel().selectFirst();
            }
        } else if (message.startsWith(ChatProtocol.RES_USER_ITEM)) {
            String u = message.substring(message.indexOf(ChatProtocol.SEPARATOR) + 1);
            if (u.startsWith(client.getUsername() + " (")) return; 
            
            Platform.runLater(() -> {
                if (privateUserCombo != null && !privateUserCombo.getItems().contains(u)) {
                    privateUserCombo.getItems().add(u);
                }
                if (!onlineUsersObservable.contains(u)) {
                    onlineUsersObservable.add(u);
                }
            });
        } else if (message.startsWith(ChatProtocol.RES_USERS_COUNT)) {
            Platform.runLater(() -> updateSystemLog("Users list updated"));
        } else if (message.startsWith("KICKED|")) {
            String reason = message.substring(message.indexOf("|") + 1);
            Platform.runLater(() -> {
                Alert alert = new Alert(Alert.AlertType.WARNING);
                alert.setTitle("Disconnected");
                alert.setHeaderText("You have been disconnected by the Server");
                alert.setContentText("Reason: " + reason);
                
                DialogPane dialogPane = alert.getDialogPane();
                dialogPane.setStyle("-fx-background-color: #1E293B; -fx-font-family: 'Segoe UI';");
                dialogPane.lookupAll(".label").forEach(node -> ((Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
                
                alert.showAndWait();
                System.exit(0);
            });
        }
    }

    private void addMessageToTable(String user, String msg, String targetRoom, String rawTime) {
        if (targetRoom == null || targetRoom.isEmpty()) return;
        
        String finalMsg = convertEmojis(msg);
        String displayTime;
        LocalDateTime messageDateTime;
        
        if (rawTime == null || rawTime.isEmpty()) {
            messageDateTime = LocalDateTime.now();
            displayTime = messageDateTime.format(DateTimeFormatter.ofPattern("hh:mm a"));
        } else {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_hh:mm_a");
                messageDateTime = LocalDateTime.parse(rawTime, formatter);
                displayTime = formatRelativeTime(rawTime);
            } catch (Exception e) {
                messageDateTime = LocalDateTime.now(); 
                displayTime = rawTime.replace("_", " ");
            }
        }

        ChatMessage newMessage = new ChatMessage(user, finalMsg, displayTime, messageDateTime);
        Platform.runLater(() -> {
            roomMessagesStore.putIfAbsent(targetRoom, FXCollections.observableArrayList());
            roomMessagesStore.get(targetRoom).add(newMessage);
        });
    }

    @FXML
    private void sendMsgBtnClicked() {
        String text = mainMsgInput.getText().trim();
        if (!text.isEmpty() && !currentRoom.isEmpty()) {
            client.sendPublicMessage(currentRoom + ChatProtocol.SEPARATOR + text);
            mainMsgInput.clear();
        }
    }

    @FXML
    private void sendPrivateBtnClicked() {
        String targetSelection = privateUserCombo.getValue();
        String text = privateMsgInput.getText().trim();
        if (targetSelection != null && !text.isEmpty()) {
            String target = targetSelection.split(" ")[0]; 
            String displayRoom = currentRoom.isEmpty() ? "General" : currentRoom;
            client.sendPrivateMessage(target, text);
            addMessageToTable("To " + target, text, displayRoom, null);
            privateMsgInput.clear();
        }
    }

    @FXML
    private void refreshUsersBtnClicked() {
        if (client != null) {
            onlineUsersObservable.clear();
            onlineUsersObservable.add("--- Online Users ---");
            if (privateUserCombo != null) privateUserCombo.getItems().clear();
            client.requestUsersList();
            updateSystemLog("Refreshing users list..."); 
        }
    }

    @FXML
    private void clearPrivateBtnClicked() {
        privateMsgInput.clear();
        privateUserCombo.getSelectionModel().clearSelection();
    }

    private void startClientUptime() {
        startTime = System.currentTimeMillis();
        new java.util.Timer(true).scheduleAtFixedRate(new java.util.TimerTask() {
            @Override
            public void run() {
                long elapsed = System.currentTimeMillis() - startTime;
                long s = (elapsed / 1000) % 60, m = (elapsed / (1000 * 60)) % 60, h = (elapsed / (1000 * 60 * 60));
                Platform.runLater(() -> {
                    if (clientUptimeLabel != null)
                        clientUptimeLabel.setText(String.format("| Uptime: %02d:%02d:%02d", h, m, s));
                });
            }
        }, 0, 1000);
    }
    
    private void updateSystemLog(String event) {
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String newEntry = "[" + time + "] " + event;
        Platform.runLater(() -> {
            String current = statusBar.getText();
            if (current == null || current.equals("System Log...") || current.isEmpty() || current.contains("is typing...")) {
                statusBar.setText(newEntry);
            } else {
                String updated = current + " | " + newEntry;
                String[] parts = updated.split(" \\| ");
                if (parts.length > 3) {
                    updated = parts[parts.length - 3] + " | " + parts[parts.length - 2] + " | " + parts[parts.length - 1];
                }
                statusBar.setText(updated);
            }
        });
    }
    
    @FXML
    private void exportChatBtnClicked() {
        if (currentRoom.isEmpty() || roomMessagesStore.get(currentRoom) == null || roomMessagesStore.get(currentRoom).isEmpty()) {
            updateSystemLog("No messages to export in this room."); return;
        }
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Export Chat - " + currentRoom);
        fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Text Files", "*.txt"));
        fileChooser.setInitialFileName("ChatLite_" + currentRoom + "_History.txt");
        java.io.File file = fileChooser.showSaveDialog(chatTable.getScene().getWindow());

        if (file != null) {
            try {
                StringBuilder sb = new StringBuilder();
                sb.append("=== ChatLite Conversation History ===\n");
                sb.append("Room: ").append(currentRoom).append("\n");
                sb.append("Date: ").append(java.time.LocalDate.now()).append("\n");
                sb.append("=====================================\n\n");
                for (ChatMessage msg : roomMessagesStore.get(currentRoom)) {
                    sb.append("[").append(msg.getTime()).append("] ")
                      .append(msg.getUser()).append(": ").append(msg.getMessage()).append("\n");
                }
                java.nio.file.Files.writeString(file.toPath(), sb.toString());
                updateSystemLog("Chat exported successfully to: " + file.getName());
            } catch (java.io.IOException e) {
                updateSystemLog("Error exporting chat!");
            }
        }
    }
    
    private <S, T> void formatTableColumn(TableColumn<S, T> col) {
        col.setResizable(false); 
        try { col.setReorderable(false); } catch(Exception e) {} 
        
        col.setCellFactory(tc -> {
            TableCell<S, T> cell = new TableCell<>() {
                private javafx.scene.text.Text textNode = new javafx.scene.text.Text();
                
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setGraphic(null);
                    } else {
                        String text = item.toString();
                        textNode.setText(text);
                        
                        textNode.wrappingWidthProperty().bind(col.widthProperty().subtract(15));
                        textNode.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
                        
                        if (col == msgContentCol && client != null && 
                           (text.contains("@all") || text.contains("@" + client.getUsername()))) {
                            textNode.setStyle("-fx-fill: #FFD700; -fx-font-weight: bold;");
                        } else {
                            textNode.setStyle("-fx-fill: #E4EBEE;"); 
                        }
                        
                        setGraphic(textNode);
                        setAlignment(javafx.geometry.Pos.CENTER); 
                    }
                }
            };
            cell.setPrefHeight(Control.USE_COMPUTED_SIZE);
            return cell;
        });
    }
}