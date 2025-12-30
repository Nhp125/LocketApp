package com.example.locketbaseapp.notification;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import java.util.Map;

/**
 * Data class representing the payload of a push notification.
 * This class is designed to be extensible for future notification types.
 */
public class NotificationPayload {
    
    private static final Gson gson = new Gson();
    
    // Required fields
    @SerializedName("type")
    private String type;
    
    @SerializedName("title")
    private String title;
    
    @SerializedName("body")
    private String body;
    
    // Optional fields for deep linking
    @SerializedName("target_screen")
    private String targetScreen;
    
    @SerializedName("post_id")
    private String postId;
    
    @SerializedName("user_id")
    private String userId;
    
    @SerializedName("chat_id")
    private String chatId;
    
    @SerializedName("sender_id")
    private String senderId;
    
    @SerializedName("sender_name")
    private String senderName;
    
    @SerializedName("sender_avatar")
    private String senderAvatar;
    
    @SerializedName("image_url")
    private String imageUrl;
    
    @SerializedName("action")
    private String action;
    
    @SerializedName("timestamp")
    private long timestamp;
    
    @SerializedName("priority")
    private String priority;
    
    // Extra data for extensibility
    @SerializedName("extra_data")
    private Map<String, String> extraData;
    
    // Default constructor for Gson
    public NotificationPayload() {
        this.timestamp = System.currentTimeMillis();
    }
    
    // Builder pattern for easy construction
    private NotificationPayload(Builder builder) {
        this.type = builder.type;
        this.title = builder.title;
        this.body = builder.body;
        this.targetScreen = builder.targetScreen;
        this.postId = builder.postId;
        this.userId = builder.userId;
        this.chatId = builder.chatId;
        this.senderId = builder.senderId;
        this.senderName = builder.senderName;
        this.senderAvatar = builder.senderAvatar;
        this.imageUrl = builder.imageUrl;
        this.action = builder.action;
        this.timestamp = builder.timestamp;
        this.priority = builder.priority;
        this.extraData = builder.extraData;
    }
    
    /**
     * Create NotificationPayload from FCM data payload.
     * @param data The data map from RemoteMessage
     * @return NotificationPayload instance
     */
    public static NotificationPayload fromFcmData(@NonNull Map<String, String> data) {
        NotificationPayload payload = new NotificationPayload();
        
        payload.type = data.get("type");
        payload.title = data.get("title");
        payload.body = data.get("body");
        payload.targetScreen = data.get("target_screen");
        payload.postId = data.get("post_id");
        payload.userId = data.get("user_id");
        payload.chatId = data.get("chat_id");
        payload.senderId = data.get("sender_id");
        payload.senderName = data.get("sender_name");
        payload.senderAvatar = data.get("sender_avatar");
        payload.imageUrl = data.get("image_url");
        payload.action = data.get("action");
        payload.priority = data.get("priority");
        
        String timestampStr = data.get("timestamp");
        if (timestampStr != null) {
            try {
                payload.timestamp = Long.parseLong(timestampStr);
            } catch (NumberFormatException e) {
                payload.timestamp = System.currentTimeMillis();
            }
        } else {
            payload.timestamp = System.currentTimeMillis();
        }
        
        return payload;
    }
    
    /**
     * Convert payload to Bundle for Intent extras.
     */
    public Bundle toBundle() {
        Bundle bundle = new Bundle();
        bundle.putString("type", type);
        bundle.putString("title", title);
        bundle.putString("body", body);
        bundle.putString("target_screen", targetScreen);
        bundle.putString("post_id", postId);
        bundle.putString("user_id", userId);
        bundle.putString("chat_id", chatId);
        bundle.putString("sender_id", senderId);
        bundle.putString("sender_name", senderName);
        bundle.putString("sender_avatar", senderAvatar);
        bundle.putString("image_url", imageUrl);
        bundle.putString("action", action);
        bundle.putLong("timestamp", timestamp);
        bundle.putString("priority", priority);
        return bundle;
    }
    
    /**
     * Create NotificationPayload from Intent Bundle.
     */
    public static NotificationPayload fromBundle(@Nullable Bundle bundle) {
        if (bundle == null) return null;
        
        NotificationPayload payload = new NotificationPayload();
        payload.type = bundle.getString("type");
        payload.title = bundle.getString("title");
        payload.body = bundle.getString("body");
        payload.targetScreen = bundle.getString("target_screen");
        payload.postId = bundle.getString("post_id");
        payload.userId = bundle.getString("user_id");
        payload.chatId = bundle.getString("chat_id");
        payload.senderId = bundle.getString("sender_id");
        payload.senderName = bundle.getString("sender_name");
        payload.senderAvatar = bundle.getString("sender_avatar");
        payload.imageUrl = bundle.getString("image_url");
        payload.action = bundle.getString("action");
        payload.timestamp = bundle.getLong("timestamp", System.currentTimeMillis());
        payload.priority = bundle.getString("priority");
        return payload;
    }
    
    /**
     * Convert to JSON string for logging/debugging.
     */
    public String toJson() {
        return gson.toJson(this);
    }
    
    // Getters
    public NotificationType getNotificationType() {
        return NotificationType.fromValue(type);
    }
    
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getTargetScreen() { return targetScreen; }
    public String getPostId() { return postId; }
    public String getUserId() { return userId; }
    public String getChatId() { return chatId; }
    public String getSenderId() { return senderId; }
    public String getSenderName() { return senderName; }
    public String getSenderAvatar() { return senderAvatar; }
    public String getImageUrl() { return imageUrl; }
    public String getAction() { return action; }
    public long getTimestamp() { return timestamp; }
    public String getPriority() { return priority; }
    public Map<String, String> getExtraData() { return extraData; }
    
    /**
     * Get unique notification ID based on type and related IDs.
     */
    public int getNotificationId() {
        String uniqueKey = type + "_" + (postId != null ? postId : "") 
                         + "_" + (userId != null ? userId : "")
                         + "_" + (chatId != null ? chatId : "");
        return uniqueKey.hashCode();
    }
    
    /**
     * Builder class for creating NotificationPayload instances.
     */
    public static class Builder {
        private String type;
        private String title;
        private String body;
        private String targetScreen;
        private String postId;
        private String userId;
        private String chatId;
        private String senderId;
        private String senderName;
        private String senderAvatar;
        private String imageUrl;
        private String action;
        private long timestamp = System.currentTimeMillis();
        private String priority = "high";
        private Map<String, String> extraData;
        
        public Builder setType(NotificationType type) {
            this.type = type.getValue();
            return this;
        }
        
        public Builder setTitle(String title) {
            this.title = title;
            return this;
        }
        
        public Builder setBody(String body) {
            this.body = body;
            return this;
        }
        
        public Builder setTargetScreen(String targetScreen) {
            this.targetScreen = targetScreen;
            return this;
        }
        
        public Builder setPostId(String postId) {
            this.postId = postId;
            return this;
        }
        
        public Builder setUserId(String userId) {
            this.userId = userId;
            return this;
        }
        
        public Builder setChatId(String chatId) {
            this.chatId = chatId;
            return this;
        }
        
        public Builder setSenderId(String senderId) {
            this.senderId = senderId;
            return this;
        }
        
        public Builder setSenderName(String senderName) {
            this.senderName = senderName;
            return this;
        }
        
        public Builder setSenderAvatar(String senderAvatar) {
            this.senderAvatar = senderAvatar;
            return this;
        }
        
        public Builder setImageUrl(String imageUrl) {
            this.imageUrl = imageUrl;
            return this;
        }
        
        public Builder setAction(String action) {
            this.action = action;
            return this;
        }
        
        public Builder setTimestamp(long timestamp) {
            this.timestamp = timestamp;
            return this;
        }
        
        public Builder setPriority(String priority) {
            this.priority = priority;
            return this;
        }
        
        public Builder setExtraData(Map<String, String> extraData) {
            this.extraData = extraData;
            return this;
        }
        
        public NotificationPayload build() {
            return new NotificationPayload(this);
        }
    }
}
