package com.chatlite.server;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.chatlite.shared.ChatProtocol;
import com.chatlite.shared.CryptoUtil;

public class ClientHandler implements Runnable {
    
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    public String username; 
    public String status = "Active"; 
    private Set<String> myRooms = new HashSet<>();
    private Set<String> historyLoadedRooms = new HashSet<>();
    
    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true); 

            String encryptedMessage;
            while ((encryptedMessage = in.readLine()) != null) {
                String message = CryptoUtil.decrypt(encryptedMessage);
                
                if (message.equals("PING")) {
                    sendMessage("PONG");
                    continue; 
                }
                
                if (!message.startsWith("TYPING")) {
                    ChatLiteServer.log("[DEBUG] Decrypted from " + (username != null ? username : "Unknown") + ": " + message);
                }
                processMessage(message);
            }
        } catch (IOException e) {
            ChatLiteServer.log("[ERROR] Connection error with " + username + ": " + e.getMessage());
        } finally {
            closeConnection();
        }
    }

    private String filterProfanity(String text) {
        String[] badWords = {"stupid", "idiot", "fool", "spam", "hack"}; 
        String filtered = text;
        for (String word : badWords) {
            filtered = filtered.replaceAll("(?i)\\b" + word + "\\b", "***");
        }
        if (!filtered.equals(text)) {
            ChatLiteServer.log("[SECURITY] Blocked inappropriate content from " + username);
        }
        return filtered;
    }

    private boolean handleBotCommand(String text, String roomName, String sender) {
        if (!text.startsWith("/")) return false;
        
        String reply = "";
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        if (text.equalsIgnoreCase("/time")) {
            reply = "Current Time: " + now.format(java.time.format.DateTimeFormatter.ofPattern("hh:mm:ss a"));
        } else if (text.equalsIgnoreCase("/date")) {
            reply = "Current Date: " + now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        } else if (text.equalsIgnoreCase("/day")) {
            reply = "Today is: " + now.getDayOfWeek().toString();
        } else {
            return false; 
        }
        
        String currentTime = now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_hh:mm_a"));

        if (roomName != null) {
            ChatLiteServer.broadcastToRoom(roomName, "ChatBot", currentTime, reply);
            
            String historyMsg = "ROOM_MSG " + roomName + " ChatBot " + currentTime + " " + reply;
            HistoryManager.saveMessage("Room_" + roomName, historyMsg);
            
        } else if (sender != null) {
            ClientHandler senderClient = ChatLiteServer.activeUsers.get(sender);
            if (senderClient != null) {
                senderClient.sendMessage("PM_RECV ChatBot " + currentTime + " " + reply);
            }
        }
        return true;
    }

    private void processMessage(String message) {
        String[] parts = message.split(ChatProtocol.SEPARATOR, 3); 
        String command = parts[0].toUpperCase();

        switch (command) {
            case ChatProtocol.CMD_HELLO:
                if (parts.length > 2) { 
                    this.username = parts[1];
                    String password = parts[2]; 
                    
                    if (ChatLiteServer.registeredCredentials.containsKey(this.username)) {
                        String correctPassword = ChatLiteServer.registeredCredentials.get(this.username);
                        
                        if (correctPassword.equals(password)) {
                            if (ChatLiteServer.activeUsers.containsKey(this.username)) {
                                ChatLiteServer.log("[WARN] Duplicate login attempt for: " + this.username);
                                sendMessage("ERROR|User already logged in from another session!");
                                closeConnection();
                            } else {
                                ChatLiteServer.activeUsers.put(this.username, this);
                                sendMessage(ChatProtocol.RES_WELCOME);
                                ChatLiteServer.log("[INFO] User logged in successfully: " + this.username);

                                if (ChatLiteServer.onUserJoined != null) {
                                    String clientIp = socket.getInetAddress().getHostAddress();
                                    ChatLiteServer.onUserJoined.accept(new UserSession(this.username, this.status, clientIp));
                                }

                                new Thread(() -> {
                                    try {
                                        Thread.sleep(1000);
                                        loadAllPrivateMessages();
                                    } catch (InterruptedException e) {}
                                }).start();                                
                            }
                        } else {
                            ChatLiteServer.log("[WARN] Failed login (Wrong Password) for: " + this.username);
                            sendMessage("ERROR|Incorrect password! Please try again.");
                            closeConnection();
                        }
                    } else {
                        ChatLiteServer.log("[WARN] Login rejected for unknown user: " + this.username);
                        sendMessage("ERROR|User not registered.");
                        closeConnection();
                    }
                } else {
                    sendMessage("ERROR|Missing username or password.");
                    closeConnection();
                }
            break;

            case ChatProtocol.CMD_JOIN:
                if (parts.length > 1) {
                    String room = parts[1];
                    myRooms.add(room);
                    sendMessage(ChatProtocol.RES_JOINED + ChatProtocol.SEPARATOR + room); 
                    ChatLiteServer.log("[INFO] " + this.username + " joined room: " + room);

                    if (!historyLoadedRooms.contains(room)) {
                        historyLoadedRooms.add(room);
                        new Thread(() -> {
                            try {
                                Thread.sleep(800); 
                                List<String> pastMessages = HistoryManager.getHistory("Room_" + room);
                                for (String pastMsg : pastMessages) {
                                sendMessage(pastMsg); 
                            }
                        } catch (InterruptedException e) {}
                    }).start();
                }
            }
            break;

            case ChatProtocol.CMD_MSG:
                if (parts.length > 2) {
                    String roomName = parts[1];
                    String text = filterProfanity(parts[2]); 
                    if (myRooms.contains(roomName)) {
                        
                        String currentTime = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_hh:mm_a"));

                        ChatLiteServer.broadcastToRoom(roomName, this.username, currentTime, text);
                        sendMessage(ChatProtocol.RES_SENT);
                        
                        String historyMsg = "ROOM_MSG " + roomName + " " + this.username + " " + currentTime + " " + text;
                        HistoryManager.saveMessage("Room_" + roomName, historyMsg);

                        handleBotCommand(text, roomName, null);
                    }
                }
                break;

            case ChatProtocol.CMD_PM:
                if (parts.length > 2) {
                    String targetUser = parts[1];
                    String pmText = filterProfanity(parts[2]); 
                    
                    String currentTime = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_hh:mm_a"));
                    
                    if (targetUser.equalsIgnoreCase("ChatBot")) {
                        if (!handleBotCommand(pmText, null, this.username)) {
                            sendMessage("PM_RECV ChatBot " + currentTime + " I am a bot! Try /time, /date, or /day.");
                        }
                        sendMessage(ChatProtocol.RES_PRIVATE_SENT);
                        break;
                    }

                    ChatLiteServer.sendPrivateMessage(targetUser, this.username, currentTime, pmText);
                    sendMessage(ChatProtocol.RES_PRIVATE_SENT);

                    String pmFile = HistoryManager.getPMFileName(this.username, targetUser);
                    String historyPmMsg = "PM_RECV " + this.username + " " + targetUser + " " + currentTime + " " + pmText;
                    HistoryManager.saveMessage(pmFile, historyPmMsg);

                    handleBotCommand(pmText, null, this.username);

                    ClientHandler targetClient = ChatLiteServer.activeUsers.get(targetUser);
                    if (targetClient != null) {
                        if (targetClient.status.equals("Busy")) {
                            sendMessage("PM_RECV SYSTEM " + currentTime + " [Auto-Reply]: " + targetUser + " is currently Busy and might be slow to respond.");
                        } else if (targetClient.status.equals("Away")) {
                            sendMessage("PM_RECV SYSTEM " + currentTime + " [Auto-Reply]: " + targetUser + " is currently Away.");
                        }
                    }
                }
            break;

            case "TYPING":
                if (parts.length > 2) {
                    String type = parts[1]; 
                    String target = parts[2];
                    if (type.equals("ROOM")) {
                        for (ClientHandler client : ChatLiteServer.activeUsers.values()) {
                            if (client.isInRoom(target)) {
                                client.sendMessage("TYPING_RECV ROOM " + target + " " + this.username);
                            }
                        }
                    } else if (type.equals("PM")) {
                        ClientHandler targetClient = ChatLiteServer.activeUsers.get(target);
                        if (targetClient != null) {
                            targetClient.sendMessage("TYPING_RECV PM " + target + " " + this.username);
                        }
                    }
                }
            break;

            case "STATUS":
                if (parts.length > 1) {
                    this.status = parts[1];
                    ChatLiteServer.log("[INFO] " + this.username + " changed status to: " + this.status);
                    if (ChatLiteServer.onUserStatusChanged != null) {
                        ChatLiteServer.onUserStatusChanged.accept(this.username, this.status);
                    }
                }
            break;

            case ChatProtocol.CMD_QUIT:
                sendMessage(ChatProtocol.RES_BYE);
                closeConnection();
            break;

            case ChatProtocol.CMD_USERS:
                int count = ChatLiteServer.activeUsers.size();
                sendMessage(ChatProtocol.RES_USERS_COUNT + ChatProtocol.SEPARATOR + count);
                for (ClientHandler handler : ChatLiteServer.activeUsers.values()) {
                    String userInfo = handler.username + " (" + handler.status + ")";
                    sendMessage(ChatProtocol.RES_USER_ITEM + ChatProtocol.SEPARATOR + userInfo);
                }
                sendMessage(ChatProtocol.RES_USERS_END);
            break;

            case ChatProtocol.CMD_ROOMS:
                for (String room : ChatLiteServer.DEFAULT_ROOMS) {
                    sendMessage(ChatProtocol.RES_ROOM_ITEM + ChatProtocol.SEPARATOR + room);
                }
            break;
            
            default:
                ChatLiteServer.log("[WARN] Unknown command from " + username + ": " + command);
        }
    }

    private void loadAllPrivateMessages() {
        File historyDir = new File("chat_history");
        if (!historyDir.exists()) return;

        File[] files = historyDir.listFiles((dir, name) -> 
            name.startsWith("PM_") && (name.contains("_" + this.username + ".txt") || name.startsWith("PM_" + this.username + "_"))
        );
        
        if (files != null) {
            for (File file : files) {
                List<String> pastPMs = HistoryManager.getHistory(file.getName().replace(".txt", ""));
                for (String msg : pastPMs) {
                    sendMessage(msg);
                }
            }
        }
    }

    public void sendMessage(String msg) {
        if (out != null) {
            out.println(CryptoUtil.encrypt(msg));
        }
    }

    public void closeConnection() {
        try {
            if (username != null && ChatLiteServer.activeUsers.get(username) == this) {
                ChatLiteServer.activeUsers.remove(username);
                ChatLiteServer.log("[INFO] User disconnected: " + username);
                if (ChatLiteServer.onUserLeft != null) {
                    ChatLiteServer.onUserLeft.accept(username);
                }
            }
            if (socket != null) socket.close();
            if (in != null) in.close();
            if (out != null) out.close();
        } catch (IOException e) {
            ChatLiteServer.log("[ERROR] Error closing connection: " + e.getMessage());
        }
    }
    
    public boolean isInRoom(String roomName) {
        return myRooms.contains(roomName);
    }
}