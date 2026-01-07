package com.example.locketbaseapp.notification;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;

/**
 * Manages notification channels for Android O and above.
 * Each notification type has its own channel with appropriate settings.
 */
public class NotificationChannelManager {
    
    // Channel IDs
    public static final String CHANNEL_NEW_CONTENT = "locket_new_content";
    public static final String CHANNEL_INTERACTIONS = "locket_interactions";
    public static final String CHANNEL_FRIENDS = "locket_friends";
    public static final String CHANNEL_REMINDERS = "locket_reminders";
    public static final String CHANNEL_SYSTEM = "locket_system";
    public static final String CHANNEL_CHAT = "locket_chat";
    public static final String CHANNEL_DEFAULT = "locket_default";
    
    private final Context context;
    private final NotificationManager notificationManager;
    
    public NotificationChannelManager(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }
    
    /**
     * Create all notification channels. Should be called at app startup.
     */
    public void createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return; // Channels are only needed on Android O+
        }
        
        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build();
        
        // New Content Channel - High priority
        createChannel(
                CHANNEL_NEW_CONTENT,
                "New Moments",
                "Notifications when friends share new photos",
                NotificationManager.IMPORTANCE_HIGH,
                defaultSoundUri,
                audioAttributes,
                true // vibration
        );
        
        // Interactions Channel - High priority
        createChannel(
                CHANNEL_INTERACTIONS,
                "Reactions & Likes",
                "Notifications for reactions on your posts",
                NotificationManager.IMPORTANCE_HIGH,
                defaultSoundUri,
                audioAttributes,
                true
        );
        
        // Friends Channel - High priority
        createChannel(
                CHANNEL_FRIENDS,
                "Friends",
                "Friend requests and new connections",
                NotificationManager.IMPORTANCE_HIGH,
                defaultSoundUri,
                audioAttributes,
                true
        );
        
        // Reminders Channel - Default priority
        createChannel(
                CHANNEL_REMINDERS,
                "Reminders",
                "Daily reminders to share moments",
                NotificationManager.IMPORTANCE_DEFAULT,
                defaultSoundUri,
                audioAttributes,
                false
        );
        
        // System Channel - Low priority
        createChannel(
                CHANNEL_SYSTEM,
                "System Updates",
                "App updates and announcements",
                NotificationManager.IMPORTANCE_LOW,
                null, // No sound
                null,
                false
        );
        
        // Chat Channel - High priority
        createChannel(
                CHANNEL_CHAT,
                "Messages",
                "Chat messages from friends",
                NotificationManager.IMPORTANCE_HIGH,
                defaultSoundUri,
                audioAttributes,
                true
        );
        
        // Default Channel
        createChannel(
                CHANNEL_DEFAULT,
                "General",
                "Other notifications",
                NotificationManager.IMPORTANCE_DEFAULT,
                defaultSoundUri,
                audioAttributes,
                true
        );
    }
    
    private void createChannel(String channelId, String name, String description,
                               int importance, Uri soundUri, AudioAttributes audioAttributes,
                               boolean vibration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        
        NotificationChannel channel = new NotificationChannel(channelId, name, importance);
        channel.setDescription(description);
        channel.setShowBadge(true);
        
        if (soundUri != null && audioAttributes != null) {
            channel.setSound(soundUri, audioAttributes);
        }
        
        if (vibration) {
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 250, 250, 250});
        }
        
        // Enable lights
        channel.enableLights(true);
        channel.setLightColor(0xFFFFD700); // Gold color like Locket
        
        // Lock screen visibility
        channel.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
        
        notificationManager.createNotificationChannel(channel);
    }
    
    /**
     * Get the appropriate channel ID for a notification type.
     */
    public static String getChannelForType(NotificationType type) {
        switch (type) {
            case NEW_CONTENT:
                return CHANNEL_NEW_CONTENT;
            case INTERACTION:
                return CHANNEL_INTERACTIONS;
            case FRIEND_CONNECTION:
                return CHANNEL_FRIENDS;
            case REMINDER:
                return CHANNEL_REMINDERS;
            case SYSTEM_ANNOUNCEMENT:
                return CHANNEL_SYSTEM;
            case CHAT_MESSAGE:
                return CHANNEL_CHAT;
            default:
                return CHANNEL_DEFAULT;
        }
    }
    
    /**
     * Check if notifications are enabled for the app.
     */
    public boolean areNotificationsEnabled() {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }
    
    /**
     * Check if a specific channel is enabled.
     */
    public boolean isChannelEnabled(String channelId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return areNotificationsEnabled();
        }
        
        NotificationChannel channel = notificationManager.getNotificationChannel(channelId);
        if (channel == null) {
            return false;
        }
        
        return channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }
    
    /**
     * Delete a notification channel.
     */
    public void deleteChannel(String channelId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel(channelId);
        }
    }
    
    /**
     * Cancel a specific notification.
     */
    public void cancelNotification(int notificationId) {
        notificationManager.cancel(notificationId);
    }
    
    /**
     * Cancel all notifications.
     */
    public void cancelAllNotifications() {
        notificationManager.cancelAll();
    }
}
