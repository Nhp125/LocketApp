package com.example.locketbaseapp.notification;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper class for integrating push notifications throughout the app.
 * Provides simple static methods to trigger notifications from Activities.
 * 
 * This version uses DirectNotificationSender to send FCM notifications
 * directly from the Android client without Cloud Functions.
 * 
 * INTEGRATION GUIDE:
 * 
 * 1. NEW POST NOTIFICATION (CameraActivity.java)
 * After successfully creating a post, add:
 * ```java
 * NotificationHelper.notifyNewPost(
 *     this,
 *     docRef.getId(),    // postId from Firestore
 *     publicUrl,         // imageUrl
 *     caption           // caption text
 * );
 * ```
 * 
 * 2. REACTION NOTIFICATION (PostFeedController.java / ReactionAdapter.java)
 * When adding a reaction to someone else's post, add:
 * ```java
 * NotificationHelper.notifyReaction(
 *     context,
 *     postId,           // The post that was reacted to
 *     postOwnerId,      // The owner of the post (not current user)
 *     postImageUrl,     // Image URL of the post
 *     emoji             // The reaction emoji (e.g., "❤️")
 * );
 * ```
 * 
 * 3. FRIEND REQUEST NOTIFICATION (SearchActivity.java)
 * When sending a friend request, add:
 * ```java
 * NotificationHelper.notifyFriendRequest(
 *     context,
 *     targetUserId      // The user receiving the request
 * );
 * ```
 * 
 * 4. FRIEND ACCEPTED NOTIFICATION (SearchActivity.java)
 * When accepting a friend request, add:
 * ```java
 * NotificationHelper.notifyFriendAccepted(
 *     context,
 *     requesterId       // The user who sent the original request
 * );
 * ```
 * 
 * 5. CHAT MESSAGE NOTIFICATION (ChatActivity.java)
 * After sending a message, add:
 * ```java
 * NotificationHelper.notifyNewMessage(
 *     context,
 *     friendId,         // The recipient
 *     chatId,           // The chat ID
 *     messageText       // Preview of the message
 * );
 * ```
 */
public class NotificationHelper {
    
    private static final String TAG = "NotificationHelper";
    
    /**
     * Notify friends about a new post.
     * Call this after successfully creating a post in CameraActivity.
     */
    public static void notifyNewPost(@NonNull Context context,
                                     @NonNull String postId,
                                     @Nullable String imageUrl,
                                     @Nullable String caption) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        String userId = currentUser.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        // Get current user info for the notification
        db.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    if (displayName == null) displayName = "Someone";
                    
                    // Get list of friends to notify
                    final String senderName = displayName;
                    db.collection("users").document(userId).collection("friends")
                            .get()
                            .addOnSuccessListener(friendsSnapshot -> {
                                List<String> friendIds = new ArrayList<>();
                                for (DocumentSnapshot friendDoc : friendsSnapshot) {
                                    friendIds.add(friendDoc.getId());
                                }
                                
                                if (!friendIds.isEmpty()) {
                                    String photoUrl = doc.getString("photoUrl");
                                    DirectNotificationSender.getInstance(context).notifyNewPost(
                                            postId,
                                            imageUrl,
                                            caption,
                                            userId,
                                            senderName,
                                            photoUrl,
                                            friendIds
                                    );
                                    Log.d(TAG, "New post notification sent to " + friendIds.size() + " friends");
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to get user info for notification", e);
                });
    }
    
    /**
     * Notify post owner about a reaction.
     * Call this when a user reacts to someone else's post.
     */
    public static void notifyReaction(@NonNull Context context,
                                      @NonNull String postId,
                                      @NonNull String postOwnerId,
                                      @Nullable String postImageUrl,
                                      @NonNull String emoji) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        String userId = currentUser.getUid();
        
        // Don't notify if user reacted to their own post
        if (userId.equals(postOwnerId)) {
            return;
        }
        
        // Get current user info
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    String photoUrl = doc.getString("photoUrl");
                    if (displayName == null) displayName = "Someone";
                    
                    DirectNotificationSender.getInstance(context).notifyReaction(
                            postId,
                            postOwnerId,
                            postImageUrl,
                            userId,
                            displayName,
                            photoUrl,
                            emoji
                    );
                    
                    Log.d(TAG, "Reaction notification sent");
                });
    }
    
    /**
     * Notify user about a friend request.
     * Call this when sending a friend request.
     */
    public static void notifyFriendRequest(@NonNull Context context,
                                           @NonNull String targetUserId) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        String userId = currentUser.getUid();
        
        // Get current user info
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    String photoUrl = doc.getString("photoUrl");
                    
                    if (displayName == null) displayName = "Someone";
                    
                    DirectNotificationSender.getInstance(context).notifyFriendRequest(
                            targetUserId,
                            userId,
                            displayName,
                            photoUrl
                    );
                    
                    Log.d(TAG, "Friend request notification sent");
                });
    }
    
    /**
     * Notify user that their friend request was accepted.
     * Call this when accepting a friend request.
     */
    public static void notifyFriendAccepted(@NonNull Context context,
                                            @NonNull String requesterId) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        String userId = currentUser.getUid();
        
        // Get current user info
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    String photoUrl = doc.getString("photoUrl");
                    
                    if (displayName == null) displayName = "Someone";
                    
                    DirectNotificationSender.getInstance(context).notifyFriendAccepted(
                            requesterId,
                            userId,
                            displayName,
                            photoUrl
                    );
                    
                    Log.d(TAG, "Friend accepted notification sent");
                });
    }
    
    /**
     * Notify user about a new chat message.
     * Call this after sending a message in ChatActivity.
     */
    public static void notifyNewMessage(@NonNull Context context,
                                        @NonNull String receiverId,
                                        @NonNull String chatId,
                                        @NonNull String messagePreview) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        String userId = currentUser.getUid();
        
        // Don't notify yourself
        if (userId.equals(receiverId)) {
            return;
        }
        
        // Get current user info
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    String displayName = doc.getString("displayName");
                    String photoUrl = doc.getString("photoUrl");
                    
                    if (displayName == null) displayName = "New Message";
                    
                    DirectNotificationSender.getInstance(context).notifyNewMessage(
                            chatId,
                            receiverId,
                            userId,
                            displayName,
                            photoUrl,
                            messagePreview
                    );
                    
                    Log.d(TAG, "Chat message notification sent");
                });
    }
    
    /**
     * Send a reminder notification to the current user.
     * Can be used for manual reminders or testing.
     */
    public static void sendReminder(@NonNull Context context,
                                    @Nullable String customTitle,
                                    @Nullable String customMessage) {
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;
        
        // For reminders, we show a local notification instead of sending via FCM
        // since the user is sending to themselves
        Log.d(TAG, "Reminder notification - use local notification instead");
    }
    
    /**
     * Check if notifications are enabled for this app.
     */
    public static boolean areNotificationsEnabled(@NonNull Context context) {
        NotificationChannelManager channelManager = new NotificationChannelManager(context);
        return channelManager.areNotificationsEnabled();
    }
    
    /**
     * Initialize FCM token for the current user.
     * Call this after successful login.
     */
    public static void initializeForCurrentUser(@NonNull Context context) {
        FCMTokenManager tokenManager = FCMTokenManager.getInstance(context);
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String token = tokenManager.getCurrentToken();
            if (token != null) {
                tokenManager.registerTokenForUser(currentUser.getUid(), token);
            }
        }
    }
    
    /**
     * Unregister FCM token for logout.
     * Call this before logging out.
     */
    public static void cleanupOnLogout(@NonNull Context context) {
        FCMTokenManager tokenManager = FCMTokenManager.getInstance(context);
        
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            tokenManager.unregisterTokenForUser(currentUser.getUid());
        }
        
        // Unsubscribe from daily reminder topic
        tokenManager.unsubscribeFromTopic(FCMTokenManager.TOPIC_DAILY_REMINDER);
    }
}
