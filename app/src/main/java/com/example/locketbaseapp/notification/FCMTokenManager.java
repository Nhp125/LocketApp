package com.example.locketbaseapp.notification;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

/**
 * Manages FCM device tokens.
 * Handles token registration, updates, and removal in Firestore.
 * Tokens are stored per user to support multi-device scenarios.
 */
public class FCMTokenManager {
    
    private static final String TAG = "FCMTokenManager";
    private static final String PREFS_NAME = "fcm_token_prefs";
    private static final String KEY_TOKEN = "fcm_token";
    private static final String KEY_TOKEN_TIMESTAMP = "fcm_token_timestamp";
    
    private final Context context;
    private final FirebaseFirestore db;
    private final SharedPreferences prefs;
    
    // Singleton instance
    private static FCMTokenManager instance;
    
    private FCMTokenManager(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.db = FirebaseFirestore.getInstance();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
    
    public static synchronized FCMTokenManager getInstance(@NonNull Context context) {
        if (instance == null) {
            instance = new FCMTokenManager(context);
        }
        return instance;
    }
    
    /**
     * Initialize token management. Should be called at app startup.
     * Fetches current token and registers it if user is logged in.
     */
    public void initialize() {
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Log.w(TAG, "Failed to get FCM token", task.getException());
                        return;
                    }
                    
                    String token = task.getResult();
                    Log.d(TAG, "FCM Token: " + token);
                    
                    // Check if token changed
                    String savedToken = prefs.getString(KEY_TOKEN, null);
                    if (token != null && !token.equals(savedToken)) {
                        onTokenRefresh(token);
                    }
                });
    }
    
    /**
     * Called when FCM token is refreshed.
     * Updates the token in Firestore for the current user.
     */
    public void onTokenRefresh(@NonNull String newToken) {
        // Save token locally
        prefs.edit()
                .putString(KEY_TOKEN, newToken)
                .putLong(KEY_TOKEN_TIMESTAMP, System.currentTimeMillis())
                .apply();
        
        Log.d(TAG, "Token refreshed: " + newToken.substring(0, Math.min(20, newToken.length())) + "...");
        
        // Register with Firestore if user is logged in
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            registerTokenForUser(currentUser.getUid(), newToken);
        }
    }
    
    /**
     * Register the FCM token for a specific user.
     * Called after login or when token refreshes.
     */
    public void registerTokenForUser(@NonNull String userId, @NonNull String token) {
        // Create device info
        Map<String, Object> deviceInfo = new HashMap<>();
        deviceInfo.put("token", token);
        deviceInfo.put("platform", "android");
        deviceInfo.put("deviceModel", Build.MODEL);
        deviceInfo.put("deviceBrand", Build.BRAND);
        deviceInfo.put("osVersion", String.valueOf(Build.VERSION.SDK_INT));
        deviceInfo.put("appVersion", getAppVersion());
        deviceInfo.put("lastUpdated", FieldValue.serverTimestamp());
        deviceInfo.put("isActive", true);
        
        // Use device ID as document ID for the token
        String deviceId = getDeviceId();
        
        // Store in user's tokens subcollection
        db.collection("users").document(userId)
                .collection("fcmTokens").document(deviceId)
                .set(deviceInfo)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "FCM token registered for user: " + userId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to register FCM token", e);
                });
        
        // Also update the main user document with the latest token
        // This is for simple queries when sending to single devices
        db.collection("users").document(userId)
                .update("fcmToken", token, "fcmTokenUpdated", FieldValue.serverTimestamp())
                .addOnFailureListener(e -> {
                    // If update fails (field might not exist), try set with merge
                    Map<String, Object> tokenData = new HashMap<>();
                    tokenData.put("fcmToken", token);
                    tokenData.put("fcmTokenUpdated", FieldValue.serverTimestamp());
                    db.collection("users").document(userId)
                            .set(tokenData, com.google.firebase.firestore.SetOptions.merge());
                });
    }
    
    /**
     * Unregister the current device's token for a user.
     * Called during logout.
     */
    public void unregisterTokenForUser(@NonNull String userId) {
        String deviceId = getDeviceId();
        String token = prefs.getString(KEY_TOKEN, null);
        
        // Mark token as inactive
        db.collection("users").document(userId)
                .collection("fcmTokens").document(deviceId)
                .update("isActive", false, "deactivatedAt", FieldValue.serverTimestamp())
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "FCM token unregistered for user: " + userId);
                })
                .addOnFailureListener(e -> {
                    // If update fails, delete the document
                    db.collection("users").document(userId)
                            .collection("fcmTokens").document(deviceId)
                            .delete();
                });
        
        // Clear from main user document
        db.collection("users").document(userId)
                .update("fcmToken", FieldValue.delete());
    }
    
    /**
     * Delete all tokens for a user (for account deletion).
     */
    public void deleteAllTokensForUser(@NonNull String userId) {
        db.collection("users").document(userId)
                .collection("fcmTokens")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot) {
                        doc.getReference().delete();
                    }
                    Log.d(TAG, "All FCM tokens deleted for user: " + userId);
                });
    }
    
    /**
     * Get the currently saved token.
     */
    public String getCurrentToken() {
        return prefs.getString(KEY_TOKEN, null);
    }
    
    /**
     * Check if we have a valid token.
     */
    public boolean hasValidToken() {
        return getCurrentToken() != null;
    }
    
    /**
     * Force refresh the token.
     */
    public void forceTokenRefresh() {
        FirebaseMessaging.getInstance().deleteToken()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Get new token
                        FirebaseMessaging.getInstance().getToken()
                                .addOnSuccessListener(this::onTokenRefresh);
                    }
                });
    }
    
    /**
     * Subscribe to a topic for broadcast notifications.
     */
    public void subscribeToTopic(@NonNull String topic) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Subscribed to topic: " + topic);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to subscribe to topic: " + topic, e);
                });
    }
    
    /**
     * Unsubscribe from a topic.
     */
    public void unsubscribeFromTopic(@NonNull String topic) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Unsubscribed from topic: " + topic);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to unsubscribe from topic: " + topic, e);
                });
    }
    
    /**
     * Get a unique device identifier.
     */
    private String getDeviceId() {
        String deviceId = prefs.getString("device_id", null);
        if (deviceId == null) {
            deviceId = java.util.UUID.randomUUID().toString();
            prefs.edit().putString("device_id", deviceId).apply();
        }
        return deviceId;
    }
    
    /**
     * Get app version name.
     */
    private String getAppVersion() {
        try {
            return context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0)
                    .versionName;
        } catch (Exception e) {
            return "unknown";
        }
    }
    
    // Topic constants for common subscriptions
    public static final String TOPIC_ALL_USERS = "all_users";
    public static final String TOPIC_ANNOUNCEMENTS = "announcements";
    public static final String TOPIC_UPDATES = "app_updates";
    public static final String TOPIC_DAILY_REMINDER = "daily_reminder";
}
