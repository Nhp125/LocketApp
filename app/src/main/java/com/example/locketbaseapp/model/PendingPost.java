package com.example.locketbaseapp.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "pending_posts")
public class PendingPost {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String filePath;
    public String caption;
    public String visibleToJson; // Keep simple, JSON string
    public boolean isSecure;
    public long createdAt;

    public PendingPost(String filePath, String caption, String visibleToJson, boolean isSecure, long createdAt) {
        this.filePath = filePath;
        this.caption = caption;
        this.visibleToJson = visibleToJson;
        this.isSecure = isSecure;
        this.createdAt = createdAt;
    }
}
