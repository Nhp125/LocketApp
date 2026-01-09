package com.example.locketbaseapp.notification;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Direct notification sender using FCM HTTP v1 API
 * Sends push notifications directly from Android client without Cloud Functions
 * 
 * SETUP:
 * 1. Download Service Account JSON from Firebase Console
 * 2. Place it in app/src/main/assets/service-account.json
 * 3. Update FCM_PROJECT_ID with your project ID
 * 
 * NOTE: For production apps, the service account should be stored on a secure backend
 * This approach is suitable for development/testing
 */
public class DirectNotificationSender {
    
    private static final String TAG = "DirectNotificationSender";
    
    // FCM HTTP v1 API endpoint
    private static final String FCM_PROJECT_ID = "locketclone-f84b2";
    private static final String FCM_API_URL = "https://fcm.googleapis.com/v1/projects/" + FCM_PROJECT_ID + "/messages:send";
    private static final String FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    
    private final OkHttpClient client;
    private final FirebaseFirestore db;
    private final ExecutorService executor;
    private final Context context;
    
    private String cachedAccessToken;
    private long tokenExpiryTime;
    
    private static DirectNotificationSender instance;
    
    public static synchronized DirectNotificationSender getInstance(Context context) {
        if (instance == null) {
            instance = new DirectNotificationSender(context.getApplicationContext());
        }
        return instance;
    }
    
    // Convenience method for when context is not immediately available
    public static DirectNotificationSender getInstance() {
        if (instance == null) {
            throw new IllegalStateException("DirectNotificationSender not initialized. Call getInstance(Context) first.");
        }
        return instance;
    }
    
    private DirectNotificationSender(Context context) {
        this.context = context;
        this.client = new OkHttpClient();
        this.db = FirebaseFirestore.getInstance();
        this.executor = Executors.newSingleThreadExecutor();
    }
    
    /**
     * Get OAuth 2.0 access token for FCM v1 API
     */
    private String getAccessToken() {
        // Check if we have a valid cached token
        if (cachedAccessToken != null && System.currentTimeMillis() < tokenExpiryTime) {
            return cachedAccessToken;
        }
        
        try {
            InputStream serviceAccount = context.getAssets().open("service-account.json");
            GoogleCredentials credentials = GoogleCredentials
                    .fromStream(serviceAccount)
                    .createScoped(Collections.singletonList(FCM_SCOPE));
            
            credentials.refreshIfExpired();
            cachedAccessToken = credentials.getAccessToken().getTokenValue();
            // Token expires in 1 hour, refresh 5 minutes before expiry
            tokenExpiryTime = System.currentTimeMillis() + (55 * 60 * 1000);
            
            serviceAccount.close();
            return cachedAccessToken;
            
        } catch (IOException e) {
            Log.e(TAG, "Failed to get access token. Make sure service-account.json is in assets folder.", e);
            return null;
        }
    }
    
    /**
     * Send notification to a specific user by their userId.
     * Queries active FCM tokens from subcollection, with fallback to main document.
     */
    public void sendToUser(String targetUserId, String title, String body, 
                           NotificationType type, String senderId, String senderName,
                           String senderAvatar, String imageUrl, String contentId) {
        
        Log.d(TAG, "Sending notification to user: " + targetUserId + ", type: " + type.getValue());
        
        // Get active FCM tokens for the target user
        db.collection("users").document(targetUserId)
                .collection("fcmTokens")
                .whereEqualTo("isActive", true)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<String> tokens = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String token = doc.getString("token");
                        if (token != null && !token.isEmpty()) {
                            tokens.add(token);
                            Log.d(TAG, "Found active token for user: " + targetUserId);
                        }
                    }
                    
                    if (!tokens.isEmpty()) {
                        Log.d(TAG, "Sending to " + tokens.size() + " tokens for user: " + targetUserId);
                        sendToTokens(tokens, title, body, type, senderId, senderName, 
                                senderAvatar, imageUrl, contentId, targetUserId);
                    } else {
                        Log.w(TAG, "No active FCM tokens in subcollection for user: " + targetUserId + ", trying fallback");
                        // Fallback: try getting token from main user document
                        tryFallbackToken(targetUserId, title, body, type, senderId, senderName, senderAvatar, imageUrl, contentId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to get FCM tokens for user: " + targetUserId + ", trying fallback", e);
                    // Fallback: try getting token from main user document
                    tryFallbackToken(targetUserId, title, body, type, senderId, senderName, senderAvatar, imageUrl, contentId);
                });
    }
    
    /**
     * Fallback: Get token from main user document if subcollection fails.
     */
    private void tryFallbackToken(String targetUserId, String title, String body,
                                   NotificationType type, String senderId, String senderName,
                                   String senderAvatar, String imageUrl, String contentId) {
        db.collection("users").document(targetUserId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    String fallbackToken = userDoc.getString("fcmToken");
                    if (fallbackToken != null && !fallbackToken.isEmpty()) {
                        Log.d(TAG, "Using fallback fcmToken from user document: " + targetUserId);
                        sendToTokens(Collections.singletonList(fallbackToken), title, body, 
                                type, senderId, senderName, senderAvatar, imageUrl, contentId, targetUserId);
                    } else {
                        Log.e(TAG, "No FCM token found for user (including fallback): " + targetUserId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to get fallback token for user: " + targetUserId, e);
                });
    }
    
    /**
     * Send notification to multiple users (e.g., all friends)
     */
    public void sendToUsers(List<String> targetUserIds, String title, String body,
                            NotificationType type, String senderId, String senderName,
                            String senderAvatar, String imageUrl, String contentId) {
        
        for (String userId : targetUserIds) {
            sendToUser(userId, title, body, type, senderId, senderName, senderAvatar, imageUrl, contentId);
        }
    }
    
    /**
     * Send notification directly to FCM tokens
     */
    private void sendToTokens(List<String> tokens, String title, String body,
                              NotificationType type, String senderId, String senderName,
                              String senderAvatar, String imageUrl, String contentId, String targetUserId) {
        
        executor.execute(() -> {
            String accessToken = getAccessToken();
            if (accessToken == null) {
                Log.e(TAG, "Cannot send notification: No access token");
                return;
            }
            
            for (String token : tokens) {
                try {
                    JSONObject payload = buildNotificationPayload(
                            token, title, body, type, senderId, senderName, 
                            senderAvatar, imageUrl, contentId, targetUserId
                    );
                    
                    sendFcmRequest(payload, accessToken);
                    
                } catch (JSONException e) {
                    Log.e(TAG, "Failed to build notification payload", e);
                }
            }
        });
    }
    
    /**
     * Build FCM v1 API notification payload
     */
    private JSONObject buildNotificationPayload(String token, String title, String body,
                                                 NotificationType type, String senderId,
                                                 String senderName, String senderAvatar,
                                                 String imageUrl, String contentId, String targetUserId) throws JSONException {
        
        // Build the message object
        JSONObject message = new JSONObject();
        message.put("token", token);
        
        // Notification part (for system tray when app is in background)
        JSONObject notification = new JSONObject();
        notification.put("title", title);
        notification.put("body", body);
        if (imageUrl != null && !imageUrl.isEmpty()) {
            notification.put("image", imageUrl);
        }
        message.put("notification", notification);
        
        // Data part (for custom handling when app is in foreground)
        // Use snake_case field names to match NotificationPayload.fromFcmData()
        JSONObject data = new JSONObject();
        data.put("type", type.getValue());
        data.put("title", title);
        data.put("body", body);
        data.put("sender_id", senderId != null ? senderId : "");
        data.put("sender_name", senderName != null ? senderName : "");
        data.put("sender_avatar", senderAvatar != null ? senderAvatar : "");
        data.put("post_id", contentId != null ? contentId : "");
        data.put("chat_id", type == NotificationType.CHAT_MESSAGE && contentId != null ? contentId : "");
        data.put("image_url", imageUrl != null ? imageUrl : "");
        data.put("user_id", targetUserId != null ? targetUserId : "");
        data.put("timestamp", String.valueOf(System.currentTimeMillis()));
        message.put("data", data);
        
        // Android specific config
        JSONObject android = new JSONObject();
        android.put("priority", "high");
        
        JSONObject androidNotification = new JSONObject();
        androidNotification.put("sound", "default");
        androidNotification.put("click_action", "OPEN_FROM_NOTIFICATION");
        androidNotification.put("channel_id", getChannelIdForType(type));
        android.put("notification", androidNotification);
        
        message.put("android", android);
        
        // Wrap in root object
        JSONObject payload = new JSONObject();
        payload.put("message", message);
        
        return payload;
    }
    
    /**
     * Get notification channel ID based on type.
     * Uses constants from NotificationChannelManager to ensure consistency.
     */
    private String getChannelIdForType(NotificationType type) {
        switch (type) {
            case NEW_CONTENT:
                return NotificationChannelManager.CHANNEL_NEW_CONTENT;
            case INTERACTION:
                return NotificationChannelManager.CHANNEL_INTERACTIONS;
            case FRIEND_CONNECTION:
                return NotificationChannelManager.CHANNEL_FRIENDS;
            case CHAT_MESSAGE:
                return NotificationChannelManager.CHANNEL_CHAT;
            case REMINDER:
                return NotificationChannelManager.CHANNEL_REMINDERS;
            case SYSTEM_ANNOUNCEMENT:
                return NotificationChannelManager.CHANNEL_SYSTEM;
            default:
                return NotificationChannelManager.CHANNEL_DEFAULT;
        }
    }
    
    /**
     * Send HTTP request to FCM v1 API
     */
    private void sendFcmRequest(JSONObject payload, String accessToken) {
        RequestBody requestBody = RequestBody.create(payload.toString(), JSON);
        
        Request request = new Request.Builder()
                .url(FCM_API_URL)
                .addHeader("Authorization", "Bearer " + accessToken)
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build();
        
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.e(TAG, "FCM request failed", e);
            }
            
            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (response.isSuccessful()) {
                    Log.d(TAG, "FCM notification sent successfully");
                } else {
                    String errorBody = response.body() != null ? response.body().string() : "No body";
                    Log.e(TAG, "FCM request failed with code: " + response.code() + ", body: " + errorBody);
                    
                    // If token expired, clear cache
                    if (response.code() == 401) {
                        cachedAccessToken = null;
                    }
                }
                response.close();
            }
        });
    }
    
    // ==================== Convenience Methods ====================
    
    /**
     * Send new post notification to all friends
     */
    public void notifyNewPost(String postId, String imageUrl, String caption,
                              String senderId, String senderName, String senderAvatar, List<String> friendIds) {
        
        String title = senderName + " đã chia sẻ ảnh mới";
        String body = caption != null && !caption.isEmpty() ? caption : "Nhấn để xem ảnh";
        
        sendToUsers(friendIds, title, body, NotificationType.NEW_CONTENT,
                senderId, senderName, senderAvatar, imageUrl, postId);
    }
    
    /**
     * Send reaction notification
     */
    public void notifyReaction(String postId, String postOwnerId, String postImageUrl,
                               String reactorId, String reactorName, String reactorAvatar, String emoji) {
        
        String title = reactorName + " đã thả " + emoji;
        String body = "trên ảnh của bạn";
        
        sendToUser(postOwnerId, title, body, NotificationType.INTERACTION,
                reactorId, reactorName, reactorAvatar, postImageUrl, postId);
    }
    
    /**
     * Send friend request notification
     */
    public void notifyFriendRequest(String targetUserId, String senderId, 
                                    String senderName, String senderAvatar) {
        
        String title = "Lời mời kết bạn mới";
        String body = senderName + " muốn kết bạn với bạn";
        
        sendToUser(targetUserId, title, body, NotificationType.FRIEND_CONNECTION,
                senderId, senderName, senderAvatar, null, senderId);
    }
    
    /**
     * Send friend accepted notification
     */
    public void notifyFriendAccepted(String targetUserId, String accepterId,
                                     String accepterName, String accepterAvatar) {
        
        String title = "Đã chấp nhận kết bạn";
        String body = accepterName + " đã chấp nhận lời mời kết bạn của bạn";
        
        sendToUser(targetUserId, title, body, NotificationType.FRIEND_CONNECTION,
                accepterId, accepterName, accepterAvatar, null, accepterId);
    }
    
    /**
     * Send new message notification
     */
    public void notifyNewMessage(String chatId, String receiverId, String senderId,
                                 String senderName, String senderAvatar, String messagePreview) {
        
        String title = senderName;
        String body = messagePreview.length() > 50 
                ? messagePreview.substring(0, 47) + "..." 
                : messagePreview;
        
        sendToUser(receiverId, title, body, NotificationType.CHAT_MESSAGE,
                senderId, senderName, senderAvatar, null, chatId);
    }
}
