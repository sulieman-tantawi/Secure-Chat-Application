package com.chatlite.server;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class UserStats {
    private final StringProperty username;
    private final IntegerProperty inbox;
    private final IntegerProperty sent;

    public UserStats(String username) {
        this.username = new SimpleStringProperty(username);
        this.inbox = new SimpleIntegerProperty(0);
        this.sent = new SimpleIntegerProperty(0);
    }

    public StringProperty usernameProperty() { return username; }
    public IntegerProperty inboxProperty() { return inbox; }
    public IntegerProperty sentProperty() { return sent; }

    public void incrementSent() {
        this.sent.set(this.sent.get() + 1);
    }

    public void incrementInbox() {
        this.inbox.set(this.inbox.get() + 1);
    }
}