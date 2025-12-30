package com.example.locketbaseapp.widget;

public class WidgetData {
    public String postId;
    public String postImagePath; // Local Post path
    public String avatarPath;    // Local Avatar Path
    public long timestamp;

    public WidgetData(String postId, String postImagePath, String avatarPath, long timestamp) {
        this.postId = postId;
        this.postImagePath = postImagePath;
        this.avatarPath = avatarPath;
        this.timestamp = timestamp;
    }
}