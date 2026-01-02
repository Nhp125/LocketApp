package com.example.locketbaseapp.notification;

import android.app.NotificationManager;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * BroadcastReceiver to handle notification action button clicks.
 * Handles accept/decline friend requests and quick reply to messages.
 */
public class NotificationActionReceiver extends BroadcastReceiver {
    
    private static final String TAG = "NotificationActionReceiver";
    
    // Action constants
    public static final String ACTION_ACCEPT_FRIEND = "com.example.locketbaseapp.ACTION_ACCEPT_FRIEND";
    public static final String ACTION_DECLINE_FRIEND = "com.example.locketbaseapp.ACTION_DECLINE_FRIEND";
    public static final String ACTION_QUICK_REPLY = "com.example.locketbaseapp.ACTION_QUICK_REPLY";
    public static final String ACTION_MARK_AS_READ = "com.example.locketbaseapp.ACTION_MARK_AS_READ";
    
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Bundle extras = intent.getExtras();
        
        if (action == null || extras == null) {
            Log.w(TAG, "Received intent with null action or extras");
            return;
        }
        
        NotificationPayload payload = NotificationPayload.fromBundle(extras);
        if (payload == null) {
            Log.w(TAG, "Could not parse notification payload");
            return;
        }
        
        Log.d(TAG, "Received action: " + action + " for notification: " + payload.getNotificationId());
        
        switch (action) {
            case ACTION_ACCEPT_FRIEND:
                handleAcceptFriend(context, payload);
                break;
                
            case ACTION_DECLINE_FRIEND:
                handleDeclineFriend(context, payload);
                break;
                
            case ACTION_QUICK_REPLY:
                handleQuickReply(context, intent, payload);
                break;
                
            case ACTION_MARK_AS_READ:
                handleMarkAsRead(context, payload);
                break;
                
            default:
                Log.w(TAG, "Unknown action: " + action);
        }
    }
    
    /**
     * Handle accepting a friend request from notification.
     */
    private void handleAcceptFriend(Context context, NotificationPayload payload) {
        String currentUserId = getCurrentUserId();
        String senderId = payload.getSenderId();
        
        if (currentUserId == null || senderId == null) {
            Log.e(TAG, "Cannot accept friend: missing user IDs");
            return;
        }
        
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        // Add to current user's friends list
        db.collection("users").document(currentUserId)
                .update(
                        "friends", FieldValue.arrayUnion(senderId),
                        "incomingRequests", FieldValue.arrayRemove(senderId)
                )
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Friend accepted successfully");
                    
                    // Add current user to sender's friends list
                    db.collection("users").document(senderId)
                            .update(
                                    "friends", FieldValue.arrayUnion(currentUserId),
                                    "sentRequests", FieldValue.arrayRemove(currentUserId)
                            );
                    
                    // Send notification to the other user that request was accepted
                    sendFriendAcceptedNotification(context, senderId, currentUserId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to accept friend", e);
                });
        
        // Dismiss the notification
        dismissNotification(context, payload.getNotificationId());
    }
    
    /**
     * Handle declining a friend request from notification.
     */
    private void handleDeclineFriend(Context context, NotificationPayload payload) {
        String currentUserId = getCurrentUserId();
        String senderId = payload.getSenderId();
        
        if (currentUserId == null || senderId == null) {
            Log.e(TAG, "Cannot decline friend: missing user IDs");
            return;
        }
        
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        // Remove from incoming requests
        db.collection("users").document(currentUserId)
                .update("incomingRequests", FieldValue.arrayRemove(senderId))
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Friend request declined");
                    
                    // Remove from sender's sent requests
                    db.collection("users").document(senderId)
                            .update("sentRequests", FieldValue.arrayRemove(currentUserId));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to decline friend request", e);
                });
        
        // Dismiss the notification
        dismissNotification(context, payload.getNotificationId());
    }
    
    /**
     * Handle quick reply to a chat message from notification.
     */
    private void handleQuickReply(Context context, Intent intent, NotificationPayload payload) {
        // Get the reply text from RemoteInput
        String replyText = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);
            if (remoteInput != null) {
                CharSequence reply = remoteInput.getCharSequence("quick_reply");
                if (reply != null) {
                    replyText = reply.toString().trim();
                }
            }
        }
        
        if (replyText == null || replyText.isEmpty()) {
            Log.w(TAG, "Empty quick reply");
            return;
        }
        String finalReplyText = replyText;
        String currentUserId = getCurrentUserId();
        String chatId = payload.getChatId();
        String receiverId = payload.getSenderId();
        
        if (currentUserId == null) {
            Log.e(TAG, "Cannot send reply: user not logged in");
            return;
        }
        
        // Determine chat ID if not provided
        if (chatId == null && receiverId != null) {
            chatId = generateChatId(currentUserId, receiverId);
        }
        
        if (chatId == null) {
            Log.e(TAG, "Cannot send reply: no chat ID");
            return;
        }
        
        // Send the message
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        Map<String, Object> message = new HashMap<>();
        message.put("senderId", currentUserId);
        message.put("receiverId", receiverId);
        message.put("content", replyText);
        message.put("timestamp", FieldValue.serverTimestamp());
        message.put("type", "text");
        message.put("read", false);
        
        String finalChatId = chatId;
        db.collection("chats").document(chatId)
                .collection("messages")
                .add(message)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "Quick reply sent successfully");
                    
                    // Update chat last message
                    Map<String, Object> chatUpdate = new HashMap<>();
                    chatUpdate.put("lastMessage", finalReplyText);
                    chatUpdate.put("lastMessageTime", FieldValue.serverTimestamp());
                    chatUpdate.put("lastSenderId", currentUserId);
                    
                    db.collection("chats").document(finalChatId)
                            .update(chatUpdate);
                    
                    // Update notification to show "Reply sent"
                    updateNotificationForReplySent(context, payload);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to send quick reply", e);
                });
    }
    
    /**
     * Handle marking messages as read from notification.
     */
    private void handleMarkAsRead(Context context, NotificationPayload payload) {
        String chatId = payload.getChatId();
        String currentUserId = getCurrentUserId();
        
        if (chatId == null || currentUserId == null) {
            return;
        }
        
        // Mark all unread messages in chat as read
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        db.collection("chats").document(chatId)
                .collection("messages")
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("read", false)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot) {
                        doc.getReference().update("read", true);
                    }
                    Log.d(TAG, "Messages marked as read");
                });
        
        // Dismiss notification
        dismissNotification(context, payload.getNotificationId());
    }
    
    /**
     * Send notification to user that their friend request was accepted.
     */
    private void sendFriendAcceptedNotification(Context context, String targetUserId, String accepterUserId) {
        // This would typically be done via backend/Cloud Functions
        // For now, we'll create the notification data
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        db.collection("users").document(accepterUserId).get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    if (displayName == null) displayName = "Someone";
                    
                    // Trigger notification via Firestore (for Cloud Function to pick up)
                    Map<String, Object> notificationData = new HashMap<>();
                    notificationData.put("type", NotificationType.FRIEND_CONNECTION.getValue());
                    notificationData.put("targetUserId", targetUserId);
                    notificationData.put("senderId", accepterUserId);
                    notificationData.put("senderName", displayName);
                    notificationData.put("action", "friend_accepted");
                    notificationData.put("title", "Friend Request Accepted");
                    notificationData.put("body", displayName + " accepted your friend request");
                    notificationData.put("timestamp", FieldValue.serverTimestamp());
                    
                    db.collection("notifications").add(notificationData);
                });
    }
    
    /**
     * Update notification to show reply was sent (for quick reply).
     */
    private void updateNotificationForReplySent(Context context, NotificationPayload payload) {
        // Create updated notification showing "Reply sent"
        NotificationPayload updatedPayload = new NotificationPayload.Builder()
                .setType(NotificationType.CHAT_MESSAGE)
                .setTitle(payload.getTitle())
                .setBody("Reply sent")
                .setChatId(payload.getChatId())
                .setSenderId(payload.getSenderId())
                .build();
        
        PushNotificationManager.getInstance(context).showNotification(updatedPayload);
        
        // Dismiss after a short delay
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            dismissNotification(context, payload.getNotificationId());
        }, 2000);
    }
    
    /**
     * Dismiss a notification by ID.
     */
    private void dismissNotification(Context context, int notificationId) {
        NotificationManager notificationManager = 
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(notificationId);
        }
    }
    
    /**
     * Generate a consistent chat ID for two users.
     */
    private String generateChatId(String userId1, String userId2) {
        // Use alphabetical ordering to ensure consistent chat ID
        if (userId1.compareTo(userId2) < 0) {
            return userId1 + "_" + userId2;
        } else {
            return userId2 + "_" + userId1;
        }
    }
    
    /**
     * Get current user ID.
     */
    private String getCurrentUserId() {
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            return FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        return null;
    }
}
