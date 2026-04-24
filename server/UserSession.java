package com.chatlite.server;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class UserSession {
    private final StringProperty username;
    private final StringProperty status;
    private final StringProperty ipAddress;

    public UserSession(String username, String status, String ipAddress) {
        this.username = new SimpleStringProperty(username);
        this.status = new SimpleStringProperty(status);
        this.ipAddress = new SimpleStringProperty(ipAddress);
    }

    public StringProperty usernameProperty() { return username; }
    public StringProperty statusProperty() { return status; }
    public StringProperty ipAddressProperty() { return ipAddress; }
}