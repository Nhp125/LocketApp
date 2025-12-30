package com.example.locketbaseapp.notification;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.ui.auth.MainActivity;
import com.example.locketbaseapp.R;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manager class responsible for building and displaying push notifications.
 * Supports all notification types defined in NotificationType enum.
 */
public class PushNotificationManager {
    
    private static final String TAG = "PushNotificationManager";
    private static final int LARGE_ICON_SIZE = 128;
    private static final int BIG_PICTURE_WIDTH = 512;
    private static final int BIG_PICTURE_HEIGHT = 256;
    
    private final Context context;
    private final NotificationManagerCompat notificationManager;
    private final ExecutorService executorService;
    
    // Singleton instance
    private static PushNotificationManager instance;
    
    private PushNotificationManager(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.notificationManager = NotificationManagerCompat.from(context);
        this.executorService = Executors.newSingleThreadExecutor();
    }
    
    public static synchronized PushNotificationManager getInstance(@NonNull Context context) {
        if (instance == null) {
            instance = new PushNotificationManager(context);
        }
        return instance;
    }
    
    /**
     * Show a push notification based on the payload.
     * This method handles image loading asynchronously.
     */
    public void showNotification(@NonNull NotificationPayload payload) {
        if (!notificationManager.areNotificationsEnabled()) {
            Log.w(TAG, "Notifications are disabled by user");
            return;
        }
        
        // Load images asynchronously if needed
        if (payload.getImageUrl() != null || payload.getSenderAvatar() != null) {
            loadImagesAndShowNotification(payload);
        } else {
            displayNotification(payload, null, null);
        }
    }
    
    /**
     * Load images (avatar and content image) then show notification.
     */
    private void loadImagesAndShowNotification(@NonNull NotificationPayload payload) {
        executorService.execute(() -> {
            Bitmap largeIcon = null;
            Bitmap bigPicture = null;
            
            try {
                // Load sender avatar as large icon
                if (payload.getSenderAvatar() != null) {
                    largeIcon = Glide.with(context)
                            .asBitmap()
                            .load(payload.getSenderAvatar())
                            .circleCrop()
                            .submit(LARGE_ICON_SIZE, LARGE_ICON_SIZE)
                            .get();
                }
                
                // Load content image for big picture style
                if (payload.getImageUrl() != null) {
                    bigPicture = Glide.with(context)
                            .asBitmap()
                            .load(payload.getImageUrl())
                            .centerCrop()
                            .submit(BIG_PICTURE_WIDTH, BIG_PICTURE_HEIGHT)
                            .get();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading notification images", e);
            }
            
            final Bitmap finalLargeIcon = largeIcon;
            final Bitmap finalBigPicture = bigPicture;
            
            displayNotification(payload, finalLargeIcon, finalBigPicture);
        });
    }
    
    /**
     * Build and display the notification.
     */
    private void displayNotification(@NonNull NotificationPayload payload,
                                     @Nullable Bitmap largeIcon,
                                     @Nullable Bitmap bigPicture) {
        
        NotificationType type = payload.getNotificationType();
        String channelId = NotificationChannelManager.getChannelForType(type);
        
        // Create pending intent for notification tap
        PendingIntent contentIntent = createContentIntent(payload);
        
        // Build notification
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notification) // Need to create this icon
                .setContentTitle(payload.getTitle())
                .setContentText(payload.getBody())
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(getPriority(payload))
                .setCategory(getCategory(type))
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setColor(ContextCompat.getColor(context, R.color.notification_accent))
                .setShowWhen(true)
                .setWhen(payload.getTimestamp());
        
        // Set large icon (sender avatar)
        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon);
        } else {
            // Use default app icon
            Bitmap defaultIcon = BitmapFactory.decodeResource(
                    context.getResources(), R.mipmap.ic_launcher_round);
            builder.setLargeIcon(defaultIcon);
        }
        
        // Set big picture style for content notifications
        if (bigPicture != null && type == NotificationType.NEW_CONTENT) {
            NotificationCompat.BigPictureStyle bigPictureStyle = 
                    new NotificationCompat.BigPictureStyle()
                            .bigPicture(bigPicture)
                            .bigLargeIcon((Bitmap) null) // Hide large icon in expanded
                            .setBigContentTitle(payload.getTitle())
                            .setSummaryText(payload.getBody());
            builder.setStyle(bigPictureStyle);
        } else {
            // Use big text style for long messages
            NotificationCompat.BigTextStyle bigTextStyle =
                    new NotificationCompat.BigTextStyle()
                            .bigText(payload.getBody())
                            .setBigContentTitle(payload.getTitle());
            builder.setStyle(bigTextStyle);
        }
        
        // Add action buttons based on notification type
        addActionButtons(builder, payload, type);
        
        // Set notification badge
        builder.setNumber(1);
        builder.setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL);
        
        // Grouping for multiple notifications
        builder.setGroup(getGroupKey(type));
        
        // Show notification
        try {
            notificationManager.notify(payload.getNotificationId(), builder.build());
            Log.d(TAG, "Notification displayed: " + payload.getTitle());
        } catch (SecurityException e) {
            Log.e(TAG, "Permission denied for notifications", e);
        }
    }
    
    /**
     * Create the pending intent for when user taps the notification.
     */
    private PendingIntent createContentIntent(@NonNull NotificationPayload payload) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction(DeepLinkHandler.ACTION_NOTIFICATION_TAP);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        
        // Add notification payload data
        intent.putExtras(payload.toBundle());
        
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        
        return PendingIntent.getActivity(
                context,
                payload.getNotificationId(),
                intent,
                flags
        );
    }
    
    /**
     * Add action buttons based on notification type.
     */
    private void addActionButtons(NotificationCompat.Builder builder,
                                  NotificationPayload payload,
                                  NotificationType type) {
        switch (type) {
            case NEW_CONTENT:
                // Add "View" action
                addViewAction(builder, payload);
                break;
                
            case INTERACTION:
                // Add "View Post" action
                addViewAction(builder, payload);
                break;
                
            case FRIEND_CONNECTION:
                if ("friend_request".equals(payload.getAction())) {
                    // Add Accept/Decline actions for friend requests
                    addFriendRequestActions(builder, payload);
                } else {
                    addViewProfileAction(builder, payload);
                }
                break;
                
            case CHAT_MESSAGE:
                // Add Reply action (Direct Reply API for Android N+)
                addQuickReplyAction(builder, payload);
                break;
                
            case REMINDER:
                // Add "Take Photo" action
                addTakePhotoAction(builder, payload);
                break;
                
            default:
                // No additional actions
                break;
        }
    }
    
    private void addViewAction(NotificationCompat.Builder builder, NotificationPayload payload) {
        Intent viewIntent = new Intent(context, MainActivity.class);
        viewIntent.setAction(DeepLinkHandler.ACTION_VIEW_POST);
        viewIntent.putExtras(payload.toBundle());
        
        PendingIntent viewPendingIntent = PendingIntent.getActivity(
                context,
                payload.getNotificationId() + 1,
                viewIntent,
                getPendingIntentFlags()
        );
        
        builder.addAction(R.drawable.ic_view, "View", viewPendingIntent);
    }
    
    private void addViewProfileAction(NotificationCompat.Builder builder, NotificationPayload payload) {
        Intent profileIntent = new Intent(context, MainActivity.class);
        profileIntent.setAction(DeepLinkHandler.ACTION_VIEW_PROFILE);
        profileIntent.putExtras(payload.toBundle());
        
        PendingIntent profilePendingIntent = PendingIntent.getActivity(
                context,
                payload.getNotificationId() + 2,
                profileIntent,
                getPendingIntentFlags()
        );
        
        builder.addAction(R.drawable.ic_profile, "View Profile", profilePendingIntent);
    }
    
    private void addFriendRequestActions(NotificationCompat.Builder builder, NotificationPayload payload) {
        // Accept action
        Intent acceptIntent = new Intent(context, NotificationActionReceiver.class);
        acceptIntent.setAction(NotificationActionReceiver.ACTION_ACCEPT_FRIEND);
        acceptIntent.putExtras(payload.toBundle());
        
        PendingIntent acceptPendingIntent = PendingIntent.getBroadcast(
                context,
                payload.getNotificationId() + 3,
                acceptIntent,
                getPendingIntentFlags()
        );
        
        builder.addAction(R.drawable.ic_accept, "Accept", acceptPendingIntent);
        
        // Decline action
        Intent declineIntent = new Intent(context, NotificationActionReceiver.class);
        declineIntent.setAction(NotificationActionReceiver.ACTION_DECLINE_FRIEND);
        declineIntent.putExtras(payload.toBundle());
        
        PendingIntent declinePendingIntent = PendingIntent.getBroadcast(
                context,
                payload.getNotificationId() + 4,
                declineIntent,
                getPendingIntentFlags()
        );
        
        builder.addAction(R.drawable.ic_decline, "Decline", declinePendingIntent);
    }
    
    private void addQuickReplyAction(NotificationCompat.Builder builder, NotificationPayload payload) {
        // For Android N+ we can use Direct Reply
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            androidx.core.app.RemoteInput remoteInput = new androidx.core.app.RemoteInput.Builder("quick_reply")
                    .setLabel("Reply...")
                    .build();
            
            Intent replyIntent = new Intent(context, NotificationActionReceiver.class);
            replyIntent.setAction(NotificationActionReceiver.ACTION_QUICK_REPLY);
            replyIntent.putExtras(payload.toBundle());
            
            PendingIntent replyPendingIntent = PendingIntent.getBroadcast(
                    context,
                    payload.getNotificationId() + 5,
                    replyIntent,
                    getPendingIntentFlags()
            );
            
            NotificationCompat.Action replyAction = new NotificationCompat.Action.Builder(
                    R.drawable.ic_reply, "Reply", replyPendingIntent)
                    .addRemoteInput(remoteInput)
                    .build();
            
            builder.addAction(replyAction);
        }
    }
    
    private void addTakePhotoAction(NotificationCompat.Builder builder, NotificationPayload payload) {
        Intent cameraIntent = new Intent(context, MainActivity.class);
        cameraIntent.setAction(DeepLinkHandler.ACTION_OPEN_CAMERA);
        cameraIntent.putExtras(payload.toBundle());
        
        PendingIntent cameraPendingIntent = PendingIntent.getActivity(
                context,
                payload.getNotificationId() + 6,
                cameraIntent,
                getPendingIntentFlags()
        );
        
        builder.addAction(R.drawable.ic_camera, "Take Photo", cameraPendingIntent);
    }
    
    private int getPendingIntentFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return flags;
    }
    
    private int getPriority(NotificationPayload payload) {
        String priority = payload.getPriority();
        if ("high".equals(priority)) {
            return NotificationCompat.PRIORITY_HIGH;
        } else if ("low".equals(priority)) {
            return NotificationCompat.PRIORITY_LOW;
        }
        return NotificationCompat.PRIORITY_DEFAULT;
    }
    
    private String getCategory(NotificationType type) {
        switch (type) {
            case NEW_CONTENT:
            case INTERACTION:
                return NotificationCompat.CATEGORY_SOCIAL;
            case CHAT_MESSAGE:
                return NotificationCompat.CATEGORY_MESSAGE;
            case REMINDER:
                return NotificationCompat.CATEGORY_REMINDER;
            case SYSTEM_ANNOUNCEMENT:
                return NotificationCompat.CATEGORY_SYSTEM;
            case FRIEND_CONNECTION:
                return NotificationCompat.CATEGORY_SOCIAL;
            default:
                return NotificationCompat.CATEGORY_EVENT;
        }
    }
    
    private String getGroupKey(NotificationType type) {
        return "com.example.locketbaseapp." + type.getValue();
    }
    
    /**
     * Cancel a specific notification by ID.
     */
    public void cancelNotification(int notificationId) {
        notificationManager.cancel(notificationId);
    }
    
    /**
     * Cancel all notifications from this app.
     */
    public void cancelAllNotifications() {
        notificationManager.cancelAll();
    }
}
