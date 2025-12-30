package com.example.locketbaseapp.notification;

/**
 * Enum defining all supported push notification types in the Locket app.
 * Each type corresponds to a specific user action or system event that triggers a notification.
 */
public enum NotificationType {
    /**
     * Triggered when a friend posts new photo/content.
     * Opens the post detail screen.
     */
    NEW_CONTENT("new_content"),
    
    /**
     * Triggered when someone likes or reacts to user's content.
     * Opens the related post with reactions.
     */
    INTERACTION("interaction"),
    
    /**
     * Triggered when a new friend is added or friend request is accepted.
     * Opens user profile or friends list.
     */
    FRIEND_CONNECTION("friend_connection"),
    
    /**
     * Triggered when user needs a reminder to post (daily/inactivity).
     * Opens camera or create-post screen.
     */
    REMINDER("reminder"),
    
    /**
     * Triggered for app updates or important announcements.
     * Opens announcement or settings page.
     */
    SYSTEM_ANNOUNCEMENT("system_announcement"),
    
    /**
     * Triggered when user receives a new chat message.
     * Opens the chat screen.
     */
    CHAT_MESSAGE("chat_message"),
    
    /**
     * Unknown notification type - fallback.
     */
    UNKNOWN("unknown");
    
    private final String value;
    
    NotificationType(String value) {
        this.value = value;
    }
    
    public String getValue() {
        return value;
    }
    
    /**
     * Parse notification type from string value.
     * @param value The string value from FCM payload
     * @return Corresponding NotificationType or UNKNOWN if not found
     */
    public static NotificationType fromValue(String value) {
        if (value == null) return UNKNOWN;
        
        for (NotificationType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return UNKNOWN;
    }
}
