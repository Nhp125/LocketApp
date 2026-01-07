package com.example.locketbaseapp.notification;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.locketbaseapp.ui.camera.CameraActivity;
import com.example.locketbaseapp.ui.feed.chat.ChatActivity;
import com.example.locketbaseapp.ui.feed.chat.ChatListActivity;
import com.example.locketbaseapp.ui.feed.PostFeedController;
import com.example.locketbaseapp.ui.profile.ProfileActivity;
import com.example.locketbaseapp.ui.camera.SearchActivity;
import com.example.locketbaseapp.ui.profile.SettingActivity;

/**
 * Handles deep linking from push notifications.
 * Parses notification payloads and creates appropriate intents to navigate
 * to the correct screens with the correct data.
 */
public class DeepLinkHandler {
    
    private static final String TAG = "DeepLinkHandler";
    
    // Intent actions for notification navigation
    public static final String ACTION_NOTIFICATION_TAP = "com.example.locketbaseapp.NOTIFICATION_TAP";
    public static final String ACTION_VIEW_POST = "com.example.locketbaseapp.VIEW_POST";
    public static final String ACTION_VIEW_PROFILE = "com.example.locketbaseapp.VIEW_PROFILE";
    public static final String ACTION_OPEN_CAMERA = "com.example.locketbaseapp.OPEN_CAMERA";
    public static final String ACTION_OPEN_CHAT = "com.example.locketbaseapp.OPEN_CHAT";
    public static final String ACTION_OPEN_FRIENDS = "com.example.locketbaseapp.OPEN_FRIENDS";
    public static final String ACTION_OPEN_SETTINGS = "com.example.locketbaseapp.OPEN_SETTINGS";
    
    // Target screen constants
    public static final String SCREEN_POST_FEED = "post_feed";
    public static final String SCREEN_POST_DETAIL = "post_detail";
    public static final String SCREEN_PROFILE = "profile";
    public static final String SCREEN_CAMERA = "camera";
    public static final String SCREEN_CHAT = "chat";
    public static final String SCREEN_CHAT_LIST = "chat_list";
    public static final String SCREEN_FRIENDS = "friends";
    public static final String SCREEN_SETTINGS = "settings";
    public static final String SCREEN_ANNOUNCEMENT = "announcement";
    
    private final Context context;
    
    public DeepLinkHandler(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }
    
    /**
     * Handle deep link from notification.
     * Returns true if navigation was handled, false otherwise.
     */
    public boolean handleNotificationIntent(@NonNull Intent intent) {
        String action = intent.getAction();
        Bundle extras = intent.getExtras();
        
        if (extras == null) {
            Log.w(TAG, "No extras in notification intent");
            return false;
        }
        
        NotificationPayload payload = NotificationPayload.fromBundle(extras);
        if (payload == null) {
            Log.w(TAG, "Could not parse notification payload");
            return false;
        }
        
        Log.d(TAG, "Handling notification: type=" + payload.getType() + 
              ", action=" + action + ", targetScreen=" + payload.getTargetScreen());
        
        // Handle based on action or notification type
        if (ACTION_VIEW_POST.equals(action)) {
            navigateToPost(payload);
            return true;
        } else if (ACTION_VIEW_PROFILE.equals(action)) {
            navigateToProfile(payload);
            return true;
        } else if (ACTION_OPEN_CAMERA.equals(action)) {
            navigateToCamera(payload);
            return true;
        } else if (ACTION_OPEN_CHAT.equals(action)) {
            navigateToChat(payload);
            return true;
        } else if (ACTION_OPEN_FRIENDS.equals(action)) {
            navigateToFriends(payload);
            return true;
        } else if (ACTION_OPEN_SETTINGS.equals(action)) {
            navigateToSettings(payload);
            return true;
        } else if (ACTION_NOTIFICATION_TAP.equals(action)) {
            // Default tap behavior - navigate based on notification type
            return handleDefaultNavigation(payload);
        } else if ("OPEN_FROM_NOTIFICATION".equals(action)) {
            // FCM background notification tap - navigate based on notification type
            Log.d(TAG, "Handling FCM background notification tap");
            return handleDefaultNavigation(payload);
        } else if (payload.getType() != null) {
            // Fallback: if we have a type but no recognized action, still navigate
            Log.d(TAG, "Fallback navigation based on payload type");
            return handleDefaultNavigation(payload);
        }
        
        return false;
    }
    
    /**
     * Handle navigation based on notification type (default tap behavior).
     */
    private boolean handleDefaultNavigation(@NonNull NotificationPayload payload) {
        NotificationType type = payload.getNotificationType();
        
        // First check if there's an explicit target screen
        String targetScreen = payload.getTargetScreen();
        if (targetScreen != null) {
            return navigateToScreen(targetScreen, payload);
        }
        
        // Otherwise navigate based on notification type
        switch (type) {
            case NEW_CONTENT:
                navigateToPost(payload);
                return true;
                
            case INTERACTION:
                navigateToPost(payload);
                return true;
                
            case FRIEND_CONNECTION:
                if ("friend_request".equals(payload.getAction())) {
                    navigateToFriends(payload);
                } else {
                    navigateToProfile(payload);
                }
                return true;
                
            case REMINDER:
                navigateToCamera(payload);
                return true;
                
            case SYSTEM_ANNOUNCEMENT:
                navigateToSettings(payload);
                return true;
                
            case CHAT_MESSAGE:
                navigateToChat(payload);
                return true;
                
            default:
                Log.w(TAG, "Unknown notification type: " + type);
                return false;
        }
    }
    
    /**
     * Navigate to a specific screen by name.
     */
    private boolean navigateToScreen(@NonNull String screenName, @NonNull NotificationPayload payload) {
        switch (screenName) {
            case SCREEN_POST_FEED:
            case SCREEN_POST_DETAIL:
                navigateToPost(payload);
                return true;
                
            case SCREEN_PROFILE:
                navigateToProfile(payload);
                return true;
                
            case SCREEN_CAMERA:
                navigateToCamera(payload);
                return true;
                
            case SCREEN_CHAT:
                navigateToChat(payload);
                return true;
                
            case SCREEN_CHAT_LIST:
                navigateToChatList(payload);
                return true;
                
            case SCREEN_FRIENDS:
                navigateToFriends(payload);
                return true;
                
            case SCREEN_SETTINGS:
            case SCREEN_ANNOUNCEMENT:
                navigateToSettings(payload);
                return true;
                
            default:
                Log.w(TAG, "Unknown target screen: " + screenName);
                return false;
        }
    }
    
    /**
     * Navigate to post detail/feed screen.
     */
    public void navigateToPost(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, PostFeedController.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        if (payload.getPostId() != null) {
            intent.putExtra("target_post_id", payload.getPostId());
        }
        if (payload.getUserId() != null) {
            intent.putExtra("target_user_id", payload.getUserId());
        }
        intent.putExtra("from_notification", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to post: " + payload.getPostId());
    }
    
    /**
     * Navigate to user profile screen.
     */
    public void navigateToProfile(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, ProfileActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        String userId = payload.getSenderId() != null ? payload.getSenderId() : payload.getUserId();
        if (userId != null) {
            intent.putExtra("user_id", userId);
            intent.putExtra("uid", userId);
        }
        intent.putExtra("from_notification", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to profile: " + userId);
    }
    
    /**
     * Navigate to camera/create post screen.
     */
    public void navigateToCamera(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, CameraActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("from_notification", true);
        intent.putExtra("open_camera", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to camera");
    }
    
    /**
     * Navigate to chat screen with specific user.
     */
    public void navigateToChat(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, ChatActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        if (payload.getChatId() != null) {
            intent.putExtra("chat_id", payload.getChatId());
        }
        // Pass friend info with keys that ChatActivity expects
        if (payload.getSenderId() != null) {
            intent.putExtra("friendId", payload.getSenderId());
            intent.putExtra("friend_uid", payload.getSenderId());
            intent.putExtra("FRIEND_UID", payload.getSenderId());
        }
        if (payload.getSenderName() != null) {
            intent.putExtra("friendName", payload.getSenderName());
            intent.putExtra("friend_name", payload.getSenderName());
            intent.putExtra("FRIEND_NAME", payload.getSenderName());
        }
        if (payload.getSenderAvatar() != null) {
            intent.putExtra("friendPhoto", payload.getSenderAvatar());
            intent.putExtra("friend_avatar", payload.getSenderAvatar());
            intent.putExtra("FRIEND_AVATAR", payload.getSenderAvatar());
        }
        intent.putExtra("from_notification", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to chat: " + payload.getChatId());
    }
    
    /**
     * Navigate to chat list screen.
     */
    public void navigateToChatList(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, ChatListActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("from_notification", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to chat list");
    }
    
    /**
     * Navigate to friends/search screen.
     */
    public void navigateToFriends(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, SearchActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        if (payload.getSenderId() != null) {
            intent.putExtra("highlight_user_id", payload.getSenderId());
        }
        intent.putExtra("from_notification", true);
        intent.putExtra("show_requests", true);
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to friends");
    }
    
    /**
     * Navigate to settings/announcement screen.
     */
    public void navigateToSettings(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, SettingActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("from_notification", true);
        
        if (payload.getAction() != null) {
            intent.putExtra("open_section", payload.getAction());
        }
        
        context.startActivity(intent);
        Log.d(TAG, "Navigating to settings");
    }
    
    /**
     * Create an intent for a specific notification type.
     * Can be used for creating PendingIntents in notifications.
     */
    @Nullable
    public static Intent createIntentForPayload(@NonNull Context context, 
                                                @NonNull NotificationPayload payload) {
        NotificationType type = payload.getNotificationType();
        Intent intent;
        
        switch (type) {
            case NEW_CONTENT:
            case INTERACTION:
                intent = new Intent(context, PostFeedController.class);
                if (payload.getPostId() != null) {
                    intent.putExtra("target_post_id", payload.getPostId());
                }
                break;
                
            case FRIEND_CONNECTION:
                if ("friend_request".equals(payload.getAction())) {
                    intent = new Intent(context, SearchActivity.class);
                    intent.putExtra("show_requests", true);
                } else {
                    intent = new Intent(context, ProfileActivity.class);
                    intent.putExtra("uid", payload.getSenderId());
                }
                break;
                
            case REMINDER:
                intent = new Intent(context, CameraActivity.class);
                intent.putExtra("open_camera", true);
                break;
                
            case SYSTEM_ANNOUNCEMENT:
                intent = new Intent(context, SettingActivity.class);
                break;
                
            case CHAT_MESSAGE:
                intent = new Intent(context, ChatActivity.class);
                intent.putExtra("FRIEND_UID", payload.getSenderId());
                intent.putExtra("FRIEND_NAME", payload.getSenderName());
                break;
                
            default:
                return null;
        }
        
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtras(payload.toBundle());
        intent.putExtra("from_notification", true);
        
        return intent;
    }
    
    /**
     * Check if an intent is from a notification.
     * Handles both foreground notifications (with custom action) and
     * background FCM notifications (with OPEN_FROM_NOTIFICATION action or data extras).
     */
    public static boolean isFromNotification(@Nullable Intent intent) {
        if (intent == null) return false;
        
        String action = intent.getAction();
        
        // Check for our custom notification actions
        if (action != null && action.startsWith("com.example.locketbaseapp.")) {
            return true;
        }
        
        // Check for FCM background notification click action
        if ("OPEN_FROM_NOTIFICATION".equals(action)) {
            return true;
        }
        
        // Check for from_notification flag
        if (intent.getBooleanExtra("from_notification", false)) {
            return true;
        }
        
        // Check for FCM data extras (when app was in background)
        Bundle extras = intent.getExtras();
        if (extras != null && extras.containsKey("type")) {
            // FCM passes data payload as intent extras
            return true;
        }
        
        return false;
    }
    
    /**
     * Get notification payload from intent if present.
     */
    @Nullable
    public static NotificationPayload getPayloadFromIntent(@Nullable Intent intent) {
        if (intent == null || intent.getExtras() == null) {
            return null;
        }
        return NotificationPayload.fromBundle(intent.getExtras());
    }
}
