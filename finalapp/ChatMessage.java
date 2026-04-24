package com.chatlite.finalapp;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import java.time.LocalDateTime;

public class ChatMessage {
    private final StringProperty user;
    private final StringProperty message;
    private final StringProperty time;
    private final LocalDateTime rawDateTime;

    public ChatMessage(String user, String message, String time, LocalDateTime rawDateTime) {
        this.user = new SimpleStringProperty(user);
        this.message = new SimpleStringProperty(message);
        this.time = new SimpleStringProperty(time);
        this.rawDateTime = rawDateTime;
    }

    public StringProperty userProperty() { return user; }
    public StringProperty messageProperty() { return message; }
    public StringProperty timeProperty() { return time; }
    
    public String getUser() { return user.get(); }
    public String getMessage() { return message.get(); }
    public String getTime() { return time.get(); }
    public LocalDateTime getRawDateTime() { return rawDateTime; }
}