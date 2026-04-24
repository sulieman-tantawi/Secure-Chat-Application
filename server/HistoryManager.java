package com.chatlite.server;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class HistoryManager {
    private static final String HISTORY_DIR = "chat_history/";

    static {
        new File(HISTORY_DIR).mkdirs();
    }

    public static synchronized void saveMessage(String targetId, String message) {
        try (PrintWriter out = new PrintWriter(new FileWriter(HISTORY_DIR + targetId + ".txt", true))) {
            out.println(message);
        } catch (IOException e) {
            System.out.println("Error saving history: " + e.getMessage());
        }
    }

    public static synchronized List<String> getHistory(String targetId) {
        List<String> history = new ArrayList<>();
        File file = new File(HISTORY_DIR + targetId + ".txt");
        if (file.exists()) {
            try {
                history = Files.readAllLines(file.toPath());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return history;
    }

    public static String getPMFileName(String user1, String user2) {
        String[] users = {user1, user2};
        Arrays.sort(users);
        return "PM_" + users[0] + "_" + users[1];
    }
}