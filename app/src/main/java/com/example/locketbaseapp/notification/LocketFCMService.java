package com.example.locketbaseapp.notification;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

/**
 * Firebase Cloud Messaging Service.
 * Handles incoming push notifications in both foreground and background states.
 * 
 * This service:
 * - Receives FCM messages
 * - Parses notification payloads
 * - Delegates to PushNotificationManager for display
 * - Handles token refresh
 */
public class LocketFCMService extends FirebaseMessagingService {
    
    private static final String TAG = "LocketFCMService";
    
    /**
     * Called when a new FCM token is generated.
     * This happens on first app start and when token is refreshed.
     */
    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d(TAG, "FCM token refreshed");
        
        // Update token in Firestore
        FCMTokenManager.getInstance(this).onTokenRefresh(token);
    }
    
    /**
     * Called when a message is received.
     * This is called for both foreground and background messages (data-only messages).
     * 
     * Note: If the app is in background and the message contains a notification payload,
     * the system tray will handle displaying the notification and this won't be called.
     * For full control, send data-only messages from your backend.
     */
    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        
        Log.d(TAG, "Message received from: " + remoteMessage.getFrom());
        
        // Check if message contains data payload
        Map<String, String> data = remoteMessage.getData();
        if (!data.isEmpty()) {
            Log.d(TAG, "Data payload: " + data);
            handleDataMessage(data);
            return;
        }
        
        // Check if message contains notification payload
        RemoteMessage.Notification notification = remoteMessage.getNotification();
        if (notification != null) {
            Log.d(TAG, "Notification payload: " + notification.getTitle());
            handleNotificationMessage(notification, data);
        }
    }
    /**
     * Handle data message when app is in foreground.
     * System already displays notification from FCM notification payload.
     * We only perform additional actions here (update UI, badges, etc.)
     */
    private void handleDataMessage(@NonNull Map<String, String> data) {
        // Parse the notification payload
        NotificationPayload payload = NotificationPayload.fromFcmData(data);
        
        if (payload.getType() == null) {
            Log.w(TAG, "Received message without type, ignoring");
            return;
        }
        
        Log.d(TAG, "Processing notification type: " + payload.getType());
        
        // Validate required fields based on type
        if (!validatePayload(payload)) {
            Log.w(TAG, "Invalid payload for type: " + payload.getType());
            return;
        }
        
        // Check if user is already viewing this chat - cancel system notification if so
        if (payload.getNotificationType() == NotificationType.CHAT_MESSAGE) {
            String activeChatId = null;
            try {
                activeChatId = com.example.locketbaseapp.ui.feed.chat.ChatActivity.activelyViewingChatId;
            } catch (Exception e) {
                Log.w(TAG, "Could not check active chat status", e);
            }
            String incomingChatId = payload.getChatId();
            
            if (activeChatId != null && activeChatId.equals(incomingChatId)) {
                Log.d(TAG, "User viewing this chat - cancelling notification: " + incomingChatId);
                // Cancel the system notification that may have been shown
                try {
                    android.app.NotificationManager nm = (android.app.NotificationManager) 
                            getSystemService(android.content.Context.NOTIFICATION_SERVICE);
                    if (nm != null) {
                        nm.cancel(payload.getNotificationId());
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Could not cancel notification", e);
                }
                // Still perform additional actions
                performAdditionalActions(payload);
                return;
            }
        }
        
        // System already displays notification from FCM payload
        // We just perform additional actions (update badges, broadcast events, etc.)
        performAdditionalActions(payload);
    }
    
    /**
     * Handle notification message (when app is in foreground).
     * Converts to our NotificationPayload format and displays.
     */
    private void handleNotificationMessage(@NonNull RemoteMessage.Notification notification,
                                           @NonNull Map<String, String> data) {
        // Create payload from notification
        NotificationPayload.Builder builder = new NotificationPayload.Builder()
                .setTitle(notification.getTitle())
                .setBody(notification.getBody());
        
        // Try to get type from data
        String type = data.get("type");
        if (type != null) {
            builder.setType(NotificationType.fromValue(type));
        } else {
            builder.setType(NotificationType.UNKNOWN);
        }
        
        // Copy other data fields
        if (data.containsKey("post_id")) {
            builder.setPostId(data.get("post_id"));
        }
        if (data.containsKey("user_id")) {
            builder.setUserId(data.get("user_id"));
        }
        if (data.containsKey("sender_id")) {
            builder.setSenderId(data.get("sender_id"));
        }
        if (data.containsKey("chat_id")) {
            builder.setChatId(data.get("chat_id"));
        }
        if (data.containsKey("image_url")) {
            builder.setImageUrl(data.get("image_url"));
        }
        
        NotificationPayload payload = builder.build();
        
        // Display notification
        PushNotificationManager.getInstance(this).showNotification(payload);
    }
    
    /**
     * Validate that required fields are present for the notification type.
     */
    private boolean validatePayload(@NonNull NotificationPayload payload) {
        // Title and body are always required
        if (payload.getTitle() == null || payload.getBody() == null) {
            return false;
        }
        
        NotificationType type = payload.getNotificationType();
        
        switch (type) {
            case NEW_CONTENT:
                // Should have post_id
                return payload.getPostId() != null || payload.getSenderId() != null;
                
            case INTERACTION:
                // Should have post_id
                return payload.getPostId() != null;
                
            case FRIEND_CONNECTION:
                // Should have sender_id
                return payload.getSenderId() != null;
                
            case CHAT_MESSAGE:
                // Should have sender_id
                return payload.getSenderId() != null;
                
            case REMINDER:
            case SYSTEM_ANNOUNCEMENT:
                // No additional required fields
                return true;
                
            default:
                return true;
        }
    }
    
    /**
     * Perform additional actions based on notification type.
     * For example, updating local caches or UI state.
     */
    private void performAdditionalActions(@NonNull NotificationPayload payload) {
        NotificationType type = payload.getNotificationType();
        
        switch (type) {
            case NEW_CONTENT:
                // Could broadcast to update feed UI if app is open
                broadcastNewContent(payload);
                break;
                
            case CHAT_MESSAGE:
                // Could update unread count badge
                broadcastNewMessage(payload);
                break;
                
            case FRIEND_CONNECTION:
                // Could update friend list cache
                broadcastFriendUpdate(payload);
                break;
                
            default:
                // No additional action
                break;
        }
    }
    
    /**
     * Broadcast that new content is available.
     */
    private void broadcastNewContent(@NonNull NotificationPayload payload) {
        android.content.Intent intent = new android.content.Intent(
                "com.example.locketbaseapp.NEW_CONTENT_AVAILABLE");
        intent.putExtras(payload.toBundle());
        sendBroadcast(intent);
    }
    
    /**
     * Broadcast that a new message was received.
     */
    private void broadcastNewMessage(@NonNull NotificationPayload payload) {
        android.content.Intent intent = new android.content.Intent(
                "com.example.locketbaseapp.NEW_MESSAGE_RECEIVED");
        intent.putExtras(payload.toBundle());
        sendBroadcast(intent);
    }
    
    /**
     * Broadcast that friend list was updated.
     */
    private void broadcastFriendUpdate(@NonNull NotificationPayload payload) {
        android.content.Intent intent = new android.content.Intent(
                "com.example.locketbaseapp.FRIEND_LIST_UPDATED");
        intent.putExtras(payload.toBundle());
        sendBroadcast(intent);
    }
    
    /**
     * Called when FCM message delivery fails.
     */
    @Override
    public void onDeletedMessages() {
        super.onDeletedMessages();
        Log.d(TAG, "Some messages were deleted before being delivered");
        // Could trigger a sync with backend here
    }
    
    /**
     * Called when an upstream message send fails.
     */
    @Override
    public void onSendError(@NonNull String msgId, @NonNull Exception exception) {
        super.onSendError(msgId, exception);
        Log.e(TAG, "Failed to send upstream message: " + msgId, exception);
    }
    
    /**
     * Called when an upstream message is sent successfully.
     */
    @Override
    public void onMessageSent(@NonNull String msgId) {
        super.onMessageSent(msgId);
        Log.d(TAG, "Upstream message sent: " + msgId);
    }
}
