package com.chatlite.finalapp;

import com.chatlite.shared.ChatProtocol;
import com.chatlite.shared.CryptoUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ChatClient {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String username;
    private MessageListener messageListener;
    private volatile boolean isDisconnecting = false;
    private volatile long lastPongTime = 0;

    public interface MessageListener {
        void onMessageReceived(String message);
    }

    public void setMessageListener(MessageListener listener) {
        this.messageListener = listener;
    }

    public String connect(String host, int port, String username, String password) {
        try {
            this.username = username;
            socket = new Socket(host, port);
            
            socket.setSoTimeout(6000); 
            
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String loginCmd = ChatProtocol.CMD_HELLO + ChatProtocol.SEPARATOR + username + ChatProtocol.SEPARATOR + password;
            out.println(CryptoUtil.encrypt(loginCmd));
            
            String rawResponse = in.readLine();
            String response = CryptoUtil.decrypt(rawResponse);
            
            if (response != null && response.equals(ChatProtocol.RES_WELCOME)) {
                startListening();
                return "SUCCESS";
            } else if (response != null && response.startsWith("ERROR|")) {
                return response.split("\\|")[1]; 
            } else {
                return "Error: Unknown server response.";
            }
        } catch (IOException e) {
            return "Connection failed: Server is offline!";
        }
    }
    
    public void disconnect() {
        isDisconnecting = true;
        try {
            if (out != null) {
                out.println(CryptoUtil.encrypt("CMD_QUIT"));
            }
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (Exception e) {
        }
    }

    private void triggerConnectionLost() {
        try { if (socket != null) socket.close(); } catch (Exception ex) {}
        javafx.application.Platform.runLater(() -> {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
            alert.setTitle("Connection Lost");
            alert.setHeaderText("Server Offline or Wi-Fi Disconnected");
            alert.setContentText("The network connection was unexpectedly lost. The application will now close.");
            
            javafx.scene.control.DialogPane dialogPane = alert.getDialogPane();
            dialogPane.setStyle("-fx-background-color: #1E293B; -fx-font-family: 'Segoe UI';");
            dialogPane.lookupAll(".label").forEach(node -> ((javafx.scene.control.Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
            
            alert.showAndWait();
            System.exit(0);
        });
    }

    private void startConnectionWatchdog() {
        lastPongTime = System.currentTimeMillis(); 
        
        Thread watchdog = new Thread(() -> {
            while (!isDisconnecting && socket != null && !socket.isClosed()) {
                try {
                    Thread.sleep(2000); 

                    if (out != null) {
                        out.println(com.chatlite.shared.CryptoUtil.encrypt("PING"));
                        
                        if (out.checkError()) {
                            throw new Exception("Network Unreachable - Error in PrintWriter");
                        }
                    }

                    long timeSinceLastPong = System.currentTimeMillis() - lastPongTime;
                    
                    if (timeSinceLastPong > 6000) {
                        System.out.println("[DEBUG] No PONG received for 6 seconds. Disconnecting...");
                        throw new Exception("Timeout: Server is dead or Network disconnected");
                    }

                } catch (Exception e) {
                    if (!isDisconnecting) {
                        isDisconnecting = true;
                        triggerConnectionLost();
                    }
                    break; 
                }
            }
        });
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private void startListening() {
        startConnectionWatchdog();

        new Thread(() -> {
            try {
                String encryptedMessage;
                while (!isDisconnecting && (encryptedMessage = in.readLine()) != null) {
                    String decryptedMessage = com.chatlite.shared.CryptoUtil.decrypt(encryptedMessage);

                    if (decryptedMessage.equals("PONG")) {
                        lastPongTime = System.currentTimeMillis();
                        continue; 
                    }

                    if (decryptedMessage.startsWith("KICKED|")) {
                        isDisconnecting = true; 
                        String reason = decryptedMessage.substring(decryptedMessage.indexOf("|") + 1);
                        javafx.application.Platform.runLater(() -> {
                            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
                            alert.setTitle("Disconnected");
                            alert.setHeaderText("You have been disconnected by the Server");
                            alert.setContentText("Reason: " + reason);
                            
                            javafx.scene.control.DialogPane dialogPane = alert.getDialogPane();
                            dialogPane.setStyle("-fx-background-color: #1E293B; -fx-font-family: 'Segoe UI';");
                            dialogPane.lookupAll(".label").forEach(node -> ((javafx.scene.control.Label)node).setStyle("-fx-text-fill: #E4EBEE;"));
                            
                            alert.showAndWait();
                            System.exit(0);
                        });
                        break; 
                    }

                    if (messageListener != null) {
                        messageListener.onMessageReceived(decryptedMessage);
                    }
                }
            } catch (java.net.SocketTimeoutException e) {
                System.out.println("[DEBUG] Socket Timeout! No data received for 6 seconds.");
                if (!isDisconnecting) {
                    isDisconnecting = true;
                    triggerConnectionLost();
                }
            } catch (Exception e) {
                if (!isDisconnecting) {
                    isDisconnecting = true;
                    triggerConnectionLost();
                }
            }
        }).start();
    }

    private void sendEncrypted(String message) {
        if (out != null) {
            out.println(CryptoUtil.encrypt(message));
        }
    }

    public void sendPublicMessage(String message) {
        sendEncrypted(ChatProtocol.CMD_MSG + ChatProtocol.SEPARATOR + message);
    }

    public void sendPrivateMessage(String targetUser, String message) {
        sendEncrypted(ChatProtocol.CMD_PRIVATE_MSG + ChatProtocol.SEPARATOR + targetUser + ChatProtocol.SEPARATOR + message);
    }
    
    public void joinRoom(String roomName) {
        sendEncrypted(ChatProtocol.CMD_JOIN + ChatProtocol.SEPARATOR + roomName);
    }
    
    public void requestUsersList() {
        sendEncrypted(ChatProtocol.CMD_USERS);
    }
    
    public void requestRoomsList() {
        sendEncrypted(ChatProtocol.CMD_ROOMS);
    }

    public void sendTypingStatus(String target, boolean isPrivate) {
        sendEncrypted("TYPING" + ChatProtocol.SEPARATOR + (isPrivate ? "PM" : "ROOM") + ChatProtocol.SEPARATOR + target);
    }

    public String getUsername() { return username; }
    
    public void sendStatusUpdate(String status) {
        sendEncrypted("STATUS" + ChatProtocol.SEPARATOR + status);
    }
}