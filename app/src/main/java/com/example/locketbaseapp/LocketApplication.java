package com.example.locketbaseapp;

import android.app.Application;
import android.util.Log;

import com.example.locketbaseapp.notification.FCMTokenManager;
import com.example.locketbaseapp.notification.NotificationChannelManager;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Application class for LocketBaseApp.
 * Initializes global components including notification channels and FCM.
 */
public class LocketApplication extends Application {
    
    private static final String TAG = "LocketApplication";
    
    private static LocketApplication instance;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.example.locketbaseapp.utils.LocaleHelper.onAttach(base));
    }
    
    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        
        Log.d(TAG, "Application starting...");
        
        // Initialize Firebase
        FirebaseApp.initializeApp(this);
        
        // Initialize notification channels (required for Android O+)
        initializeNotificationChannels();
        
        // Initialize FCM token management
        initializeFCM();
        
        // Setup auth state listener for token management
        setupAuthStateListener();
        
        Log.d(TAG, "Application initialized");
    }
    
    /**
     * Get application instance.
     */
    public static LocketApplication getInstance() {
        return instance;
    }
    
    /**
     * Initialize notification channels.
     * Must be called before showing any notifications on Android O+.
     */
    private void initializeNotificationChannels() {
        NotificationChannelManager channelManager = new NotificationChannelManager(this);
        channelManager.createNotificationChannels();
        Log.d(TAG, "Notification channels created");
    }
    
    /**
     * Initialize FCM and register token if user is logged in.
     */
    private void initializeFCM() {
        FCMTokenManager tokenManager = FCMTokenManager.getInstance(this);
        tokenManager.initialize();
        
        // Subscribe to common topics
        tokenManager.subscribeToTopic(FCMTokenManager.TOPIC_ALL_USERS);
        tokenManager.subscribeToTopic(FCMTokenManager.TOPIC_ANNOUNCEMENTS);
        
        Log.d(TAG, "FCM initialized");
    }
    
    /**
     * Setup auth state listener to handle token registration on login/logout.
     */
    private void setupAuthStateListener() {
        FirebaseAuth.getInstance().addAuthStateListener(firebaseAuth -> {
            FirebaseUser user = firebaseAuth.getCurrentUser();
            FCMTokenManager tokenManager = FCMTokenManager.getInstance(this);
            
            if (user != null) {
                // User logged in - register token
                String token = tokenManager.getCurrentToken();
                if (token != null) {
                    tokenManager.registerTokenForUser(user.getUid(), token);
                }
                
                // Subscribe to daily reminder topic
                tokenManager.subscribeToTopic(FCMTokenManager.TOPIC_DAILY_REMINDER);
                
                Log.d(TAG, "User logged in, FCM token registered");
            } else {
                // User logged out - handled in logout flow
                Log.d(TAG, "User logged out");
            }
        });
    }
    
    /**
     * Get the notification channel manager.
     */
    public NotificationChannelManager getNotificationChannelManager() {
        return new NotificationChannelManager(this);
    }
    
    /**
     * Get the FCM token manager.
     */
    public FCMTokenManager getFCMTokenManager() {
        return FCMTokenManager.getInstance(this);
    }
}
