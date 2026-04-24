package com.chatlite.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

public class ChatLiteServer {
    
    private static final int PORT = 5000;
    private static final String DB_FILE = "users_db.txt";
    
    public static java.util.function.Consumer<String> uiLogger;
    public static java.util.function.Consumer<UserSession> onUserJoined;
    public static java.util.function.Consumer<String> onUserLeft;
    public static java.util.function.BiConsumer<String, String> onUserStatusChanged;
    public static java.util.function.BiConsumer<String, String> onMessageSent;
    
    public static java.util.Map<String, String> registeredCredentials = new java.util.HashMap<>();
    public static java.net.ServerSocket serverSocket;
    
    public static void loadUsers() {
        try {
            File file = new File(DB_FILE);
            if (!file.exists()) {
                registeredCredentials.put("Khaled", "1111");
                registeredCredentials.put("Jaber", "2222");
                registeredCredentials.put("Sami", "3333");
                registeredCredentials.put("Omar", "4444");
                
                saveUsers();
                System.out.println("[DB] Created new database with default users.");
                return;
            }
            
            List<String> lines = Files.readAllLines(file.toPath());
            for (String line : lines) {
                String[] parts = line.split(",");
                if (parts.length == 2) {
                    registeredCredentials.put(parts[0], parts[1]);
                }
            }
            System.out.println("[DB] Loaded " + registeredCredentials.size() + " users from database.");
        } catch (Exception e) {
            System.out.println("[ERROR] Could not load database: " + e.getMessage());
        }
    }

    public static void saveUsers() {
        try {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, String> entry : registeredCredentials.entrySet()) {
                lines.add(entry.getKey() + "," + entry.getValue());
            }
            Files.write(new File(DB_FILE).toPath(), lines);
        } catch (Exception e) {
            System.out.println("[ERROR] Could not save to database: " + e.getMessage());
        }
    }

    public static void stopServer() {
        try {
            for (ClientHandler client : activeUsers.values()) {
                client.sendMessage("KICKED|Server is shutting down! The administrator closed the server.");
            }

            try {
                Thread.sleep(500); 
            } catch (InterruptedException e) {}

            for (ClientHandler client : activeUsers.values()) {
                client.closeConnection(); 
            }
            activeUsers.clear();

            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (Exception e) {
            System.out.println("Error stopping server: " + e.getMessage());
        }
    }

    public static void log(String message) {
        System.out.println(message);
        if (uiLogger != null) uiLogger.accept(message);
    }
    
    public static final String[] DEFAULT_ROOMS = {"General", "Networks", "Java"};
    protected static ConcurrentHashMap<String, ClientHandler> activeUsers = new ConcurrentHashMap<>();
    private static ExecutorService pool = Executors.newCachedThreadPool();

    public static void main(String[] args) {
        log("[INFO] Starting ChatLite Server...");

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            log("[INFO] Server is ONLINE on TCP Port: " + PORT);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                log("[INFO] New connection from IP: " + clientSocket.getInetAddress().getHostAddress());

                ClientHandler clientThread = new ClientHandler(clientSocket);
                pool.execute(clientThread);
            }
        } catch (IOException e) {
            System.err.println("[ERROR] Server failed to start: " + e.getMessage());
        }
    }
    
    public static void broadcastToRoom(String roomName, String sender, String time, String message) {
        log("[BROADCAST] " + sender + " to " + roomName + " at " + time + ": " + message);
        for (ClientHandler client : activeUsers.values()) {
            if (client.isInRoom(roomName)) {
                client.sendMessage("ROOM_MSG " + roomName + " " + sender + " " + time + " " + message);
            }
        }
        if (onMessageSent != null) onMessageSent.accept(sender, null);
    }

    public static void sendPrivateMessage(String targetUser, String sender, String time, String message) {
        log("[PRIVATE] " + sender + " to " + targetUser + " at " + time + ": " + message);
        ClientHandler targetClient = activeUsers.get(targetUser);
        
        if (targetClient != null) {
            targetClient.sendMessage("PM_RECV " + sender + " " + targetUser + " " + time + " " + message);
        } else {
            ClientHandler senderClient = activeUsers.get(sender);
            if (senderClient != null) senderClient.sendMessage("ERROR User " + targetUser + " is offline.");
        }
        if (onMessageSent != null) onMessageSent.accept(sender, targetUser);
    }
}