package com.example.locketbaseapp.notification;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Helper class for triggering push notifications from client-side code.
 * 
 * In production, notifications should be triggered by backend/Cloud Functions
 * watching Firestore events. This class creates notification documents that
 * Cloud Functions can process and send via FCM.
 * 
 * Usage:
 * - Call the appropriate method when an event occurs
 * - A document is created in the "notifications" collection
 * - Cloud Functions picks up the document and sends FCM notification
 * - Document is marked as "sent" or deleted
 */
public class NotificationTrigger {
    
    private static final String TAG = "NotificationTrigger";
    private static final String COLLECTION_NOTIFICATIONS = "notifications";
    private static final String COLLECTION_USERS = "users";
    
    private final FirebaseFirestore db;
    
    // Singleton instance
    private static NotificationTrigger instance;
    
    private NotificationTrigger() {
        this.db = FirebaseFirestore.getInstance();
    }
    
    public static synchronized NotificationTrigger getInstance() {
        if (instance == null) {
            instance = new NotificationTrigger();
        }
        return instance;
    }
    
    /**
     * Trigger notification when a user posts new content.
     * Sends notification to all friends of the poster.
     * 
     * @param postId      The ID of the new post
     * @param posterUid   The UID of the user who posted
     * @param posterName  Display name of the poster
     * @param posterAvatar Avatar URL of the poster
     * @param imageUrl    URL of the posted image (optional, for rich notification)
     * @param caption     Post caption (optional)
     */
    public void triggerNewContentNotification(@NonNull String postId,
                                               @NonNull String posterUid,
                                               @NonNull String posterName,
                                               @Nullable String posterAvatar,
                                               @Nullable String imageUrl,
                                               @Nullable String caption) {
        
        // Get poster's friends list
        db.collection(COLLECTION_USERS).document(posterUid).get()
                .addOnSuccessListener(doc -> {
                    List<String> friends = (List<String>) doc.get("friends");
                    if (friends == null || friends.isEmpty()) {
                        Log.d(TAG, "No friends to notify for new post");
                        return;
                    }
                    
                    // Create notification for each friend
                    for (String friendUid : friends) {
                        Map<String, Object> notificationData = createBaseNotification(
                                NotificationType.NEW_CONTENT,
                                friendUid,
                                posterName + " just shared a new moment",
                                caption != null ? caption : "Tap to see what's new!"
                        );
                        
                        notificationData.put("postId", postId);
                        notificationData.put("senderId", posterUid);
                        notificationData.put("senderName", posterName);
                        notificationData.put("senderAvatar", posterAvatar);
                        notificationData.put("imageUrl", imageUrl);
                        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_POST_DETAIL);
                        
                        saveNotification(notificationData);
                    }
                    
                    Log.d(TAG, "Triggered new content notification to " + friends.size() + " friends");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to get friends for notification", e);
                });
    }
    
    /**
     * Trigger notification when someone reacts to a post.
     * 
     * @param postId        The ID of the post
     * @param postOwnerId   The owner of the post (who receives notification)
     * @param reactorId     The user who reacted
     * @param reactorName   Name of the reactor
     * @param reactorAvatar Avatar of the reactor
     * @param reaction      The reaction emoji or type
     */
    public void triggerInteractionNotification(@NonNull String postId,
                                                @NonNull String postOwnerId,
                                                @NonNull String reactorId,
                                                @NonNull String reactorName,
                                                @Nullable String reactorAvatar,
                                                @NonNull String reaction) {
        
        // Don't notify if user reacted to their own post
        if (postOwnerId.equals(reactorId)) {
            return;
        }
        
        Map<String, Object> notificationData = createBaseNotification(
                NotificationType.INTERACTION,
                postOwnerId,
                reactorName + " reacted to your moment",
                reaction + " to your post"
        );
        
        notificationData.put("postId", postId);
        notificationData.put("senderId", reactorId);
        notificationData.put("senderName", reactorName);
        notificationData.put("senderAvatar", reactorAvatar);
        notificationData.put("action", "reaction");
        notificationData.put("reactionType", reaction);
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_POST_DETAIL);
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered interaction notification for reaction");
    }
    
    /**
     * Trigger notification when someone sends a friend request.
     * 
     * @param targetUserId  The user receiving the request
     * @param senderId      The user sending the request
     * @param senderName    Name of the sender
     * @param senderAvatar  Avatar of the sender
     */
    public void triggerFriendRequestNotification(@NonNull String targetUserId,
                                                  @NonNull String senderId,
                                                  @NonNull String senderName,
                                                  @Nullable String senderAvatar) {
        
        Map<String, Object> notificationData = createBaseNotification(
                NotificationType.FRIEND_CONNECTION,
                targetUserId,
                "Friend Request",
                senderName + " wants to be your friend"
        );
        
        notificationData.put("senderId", senderId);
        notificationData.put("senderName", senderName);
        notificationData.put("senderAvatar", senderAvatar);
        notificationData.put("action", "friend_request");
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_FRIENDS);
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered friend request notification");
    }
    
    /**
     * Trigger notification when a friend request is accepted.
     * 
     * @param targetUserId  The user who sent the original request
     * @param accepterId    The user who accepted
     * @param accepterName  Name of the accepter
     * @param accepterAvatar Avatar of the accepter
     */
    public void triggerFriendAcceptedNotification(@NonNull String targetUserId,
                                                   @NonNull String accepterId,
                                                   @NonNull String accepterName,
                                                   @Nullable String accepterAvatar) {
        
        Map<String, Object> notificationData = createBaseNotification(
                NotificationType.FRIEND_CONNECTION,
                targetUserId,
                "Friend Request Accepted",
                accepterName + " accepted your friend request!"
        );
        
        notificationData.put("senderId", accepterId);
        notificationData.put("senderName", accepterName);
        notificationData.put("senderAvatar", accepterAvatar);
        notificationData.put("action", "friend_accepted");
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_PROFILE);
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered friend accepted notification");
    }
    
    /**
     * Trigger notification when a new chat message is received.
     * 
     * @param receiverId    The user receiving the message
     * @param senderId      The user sending the message
     * @param senderName    Name of the sender
     * @param senderAvatar  Avatar of the sender
     * @param chatId        The chat ID
     * @param messagePreview Preview of the message content
     */
    public void triggerChatMessageNotification(@NonNull String receiverId,
                                                @NonNull String senderId,
                                                @NonNull String senderName,
                                                @Nullable String senderAvatar,
                                                @NonNull String chatId,
                                                @NonNull String messagePreview) {
        
        Map<String, Object> notificationData = createBaseNotification(
                NotificationType.CHAT_MESSAGE,
                receiverId,
                senderName,
                messagePreview
        );
        
        notificationData.put("senderId", senderId);
        notificationData.put("senderName", senderName);
        notificationData.put("senderAvatar", senderAvatar);
        notificationData.put("chatId", chatId);
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_CHAT);
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered chat message notification");
    }
    
    /**
     * Trigger a reminder notification for a user to post.
     * Typically called by a scheduled Cloud Function, but can be triggered manually.
     * 
     * @param userId    The user to remind
     * @param title     Custom title (optional)
     * @param message   Custom message (optional)
     */
    public void triggerReminderNotification(@NonNull String userId,
                                            @Nullable String title,
                                            @Nullable String message) {
        
        String notificationTitle = title != null ? title : "Time to share!";
        String notificationBody = message != null ? message : "Your friends miss you! Share a moment today.";
        
        Map<String, Object> notificationData = createBaseNotification(
                NotificationType.REMINDER,
                userId,
                notificationTitle,
                notificationBody
        );
        
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_CAMERA);
        notificationData.put("priority", "default");
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered reminder notification");
    }
    
    /**
     * Trigger a system/announcement notification.
     * Typically sent to topic subscribers.
     * 
     * @param topic     The topic to send to (null for specific user)
     * @param userId    Specific user ID (null for topic)
     * @param title     Announcement title
     * @param message   Announcement message
     * @param action    Optional action for deep linking
     */
    public void triggerSystemNotification(@Nullable String topic,
                                          @Nullable String userId,
                                          @NonNull String title,
                                          @NonNull String message,
                                          @Nullable String action) {
        
        Map<String, Object> notificationData = new HashMap<>();
        notificationData.put("type", NotificationType.SYSTEM_ANNOUNCEMENT.getValue());
        notificationData.put("title", title);
        notificationData.put("body", message);
        notificationData.put("timestamp", FieldValue.serverTimestamp());
        notificationData.put("status", "pending");
        notificationData.put("priority", "low");
        notificationData.put("targetScreen", DeepLinkHandler.SCREEN_SETTINGS);
        
        if (action != null) {
            notificationData.put("action", action);
        }
        
        if (topic != null) {
            notificationData.put("topic", topic);
        } else if (userId != null) {
            notificationData.put("targetUserId", userId);
        } else {
            Log.e(TAG, "System notification requires either topic or userId");
            return;
        }
        
        saveNotification(notificationData);
        Log.d(TAG, "Triggered system notification");
    }
    
    /**
     * Create base notification data map.
     */
    private Map<String, Object> createBaseNotification(NotificationType type,
                                                       String targetUserId,
                                                       String title,
                                                       String body) {
        Map<String, Object> data = new HashMap<>();
        data.put("type", type.getValue());
        data.put("targetUserId", targetUserId);
        data.put("title", title);
        data.put("body", body);
        data.put("timestamp", FieldValue.serverTimestamp());
        data.put("status", "pending"); // pending, sent, failed
        data.put("priority", "high");
        return data;
    }
    
    /**
     * Save notification to Firestore for Cloud Function processing.
     */
    private void saveNotification(Map<String, Object> notificationData) {
        db.collection(COLLECTION_NOTIFICATIONS)
                .add(notificationData)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "Notification created: " + docRef.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create notification", e);
                });
    }
    
    /**
     * Batch send notifications to multiple users.
     */
    public void triggerBatchNotification(@NonNull List<String> targetUserIds,
                                         @NonNull NotificationType type,
                                         @NonNull String title,
                                         @NonNull String body,
                                         @Nullable Map<String, Object> extraData) {
        
        com.google.firebase.firestore.WriteBatch batch = db.batch();
        
        for (String userId : targetUserIds) {
            Map<String, Object> notificationData = createBaseNotification(type, userId, title, body);
            if (extraData != null) {
                notificationData.putAll(extraData);
            }
            
            batch.set(db.collection(COLLECTION_NOTIFICATIONS).document(), notificationData);
        }
        
        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Batch notifications created for " + targetUserIds.size() + " users");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create batch notifications", e);
                });
    }
    
    /**
     * Cancel a pending notification by ID.
     */
    public void cancelNotification(@NonNull String notificationId) {
        db.collection(COLLECTION_NOTIFICATIONS).document(notificationId)
                .update("status", "cancelled")
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Notification cancelled: " + notificationId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to cancel notification", e);
                });
    }
}
