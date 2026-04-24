package com.chatlite.shared;

public class ChatProtocol {
    
    public static final String CMD_HELLO = "HELLO";
    public static final String CMD_JOIN = "JOIN";
    public static final String CMD_MSG = "MSG";
    public static final String CMD_PRIVATE_MSG = "PM";
    public static final String CMD_PM = "PM";
    public static final String CMD_USERS = "USERS";
    public static final String CMD_ROOMS = "ROOMS";
    public static final String CMD_LEAVE = "LEAVE";
    public static final String CMD_QUIT = "QUIT";

    public static final String RES_WELCOME = "200 WELCOME";
    public static final String RES_JOINED = "210 JOINED";
    public static final String RES_SENT = "211 SENT";
    public static final String RES_PRIVATE_SENT = "212 PRIVATE SENT";
    
    public static final String RES_USERS_COUNT = "213";
    public static final String RES_USER_ITEM = "213U";
    public static final String RES_USERS_END = "213 END";
    public static final String RES_ROOM_ITEM = "214";
    
    public static final String RES_LEFT = "215 LEFT";
    public static final String RES_BYE = "221 BYE";
    
    public static final String SEPARATOR = " ";
}