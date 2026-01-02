package com.example.locketbaseapp.model;

import com.google.firebase.Timestamp;
import java.util.List;
import java.util.Map;

public class Message {
    public String messageId;
    public String senderId;
    public String text;
    public Timestamp timestamp;
    public boolean isRead;
    public boolean isQuickReplyImage;
    public String imageUrl;

    // Delivery Status Fields
    public Timestamp deliveredAt;  // Time message was delivered
    public Timestamp readAt;       // Time message was read
    
    // Self-Destruct Fields
    public Long expiresAt;         // Timestamp when message auto-deletes (milliseconds)
    public Long selfDestructDuration; // Duration in milliseconds for self-destruct

    // Recall Field
    public boolean recalled;

    // Reply Fields
    public String replyPostId;
    public String replyPostImageUrl;
    public String replyPostUserName;
    public String replyPostUserAvatarUrl;
    public Long replyPostTimestamp;

    // Reactions
    public Map<String, String> reactions; // userId -> emoji

    // Default constructor required for Firestore
    public Message() {}

    public Message(String senderId, String text, Timestamp timestamp, boolean isRead) {
        this.senderId = senderId;
        this.text = text;
        this.timestamp = timestamp;
        this.isRead = isRead;
        this.imageUrl = "";
    }

    // Helper method to get status string
    public String getStatus(String currentUserId) {
        if (!senderId.equals(currentUserId)) {
            return ""; // Received messages don't show status
        }

        if (readAt != null) {
            return "Đã xem";
        } else if (deliveredAt != null) {
            return "Đã nhận";
        } else if (timestamp != null) {
            return "Đã gửi";
        } else {
            return "Đang gửi...";
        }
    }
    
    // Helper method to check if message is recalled
    public boolean isRecalled() {
        return recalled;
    }
    
    // Helper method to check if message has expired (self-destruct)
    public boolean hasExpired() {
        if (expiresAt == null) return false;
        return System.currentTimeMillis() > expiresAt;
    }

    // Getters and Setters for new fields
    public String getReplyPostUserName() {
        return replyPostUserName;
    }

    public void setReplyPostUserName(String replyPostUserName) {
        this.replyPostUserName = replyPostUserName;
    }

    public String getReplyPostUserAvatarUrl() {
        return replyPostUserAvatarUrl;
    }

    public void setReplyPostUserAvatarUrl(String replyPostUserAvatarUrl) {
        this.replyPostUserAvatarUrl = replyPostUserAvatarUrl;
    }

    public Long getReplyPostTimestamp() {
        return replyPostTimestamp;
    }

    public void setReplyPostTimestamp(Long replyPostTimestamp) {
        this.replyPostTimestamp = replyPostTimestamp;
    }
}