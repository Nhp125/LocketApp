package com.example.locketbaseapp.ui.auth;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.locketbaseapp.ui.camera.CameraActivity;
import com.example.locketbaseapp.ui.feed.PostFeedController;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.notification.DeepLinkHandler;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "MainActivity";
    private static final String PREFS_NAME = "MyAppPrefs";
    
    private DeepLinkHandler deepLinkHandler;
    
    // Notification permission launcher for Android 13+
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    Log.d(TAG, "Notification permission granted");
                } else {
                    Log.w(TAG, "Notification permission denied");
                }
            });
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        deepLinkHandler = new DeepLinkHandler(this);

        //Check SharedPreferences
        SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        
        // Check for First Run (Tutorial)
        boolean isFirstRun = sharedPreferences.getBoolean("isFirstRun", true);
        if (isFirstRun) {
            Intent intent = new Intent(this, TutorialActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        // Request notification permission for Android 13+
        requestNotificationPermission();

        // Check if user is logged in
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            // Check for deep links
            if (handleNotificationIntent(getIntent())) {
                finish();
                return;
            }
            handleNavigationLogic(); // Handle Camera, Post from gallery and Widget
            return;
        }

        boolean isLoggedIn = sharedPreferences.getBoolean("isLoggedIn", false);

        if (isLoggedIn) {
            // Check for notification deep link first
            if (handleNotificationIntent(getIntent())) {
                finish();
                return;
            }
            handleNavigationLogic();
            finish();
            return;
        }


        setContentView(R.layout.activity_main);

        Button btnCreate = findViewById(R.id.btnCreateAccount);
        Button btnLogin = findViewById(R.id.btnLogin);

        btnCreate.setOnClickListener(v -> {
            Intent intent = new Intent(this, AuthActivity.class);
            intent.putExtra("mode", "create");
            startActivity(intent);
        });

        btnLogin.setOnClickListener(v -> {
            Intent intent = new Intent(this, AuthActivity.class);
            intent.putExtra("mode", "login");
            startActivity(intent);
        });
    }
    
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        
        // Handle notification deep links when app is already running
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            if (handleNotificationIntent(intent)) {
                return;
            }
        }
        
        // Handle other intents (widget, etc.)
        handleNavigationLogic();
    }
    
    /**
     * Request notification permission for Android 13+ (API 33+)
     */
    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }
    
    /**
     * Handle notification deep link intent.
     * Returns true if the intent was handled, false otherwise.
     */
    private boolean handleNotificationIntent(Intent intent) {
        if (intent == null) return false;
        
        // Check if this is a notification intent
        if (DeepLinkHandler.isFromNotification(intent)) {
            Log.d(TAG, "Handling notification intent: " + intent.getAction());
            return deepLinkHandler.handleNotificationIntent(intent);
        }
        
        return false;
    }

    private void handleNavigationLogic() {
        Intent sourceIntent = getIntent();

        //CHECK WIDGET
        String targetPostId = sourceIntent.getStringExtra("target_post_id");
        if (targetPostId != null) {
            Intent intent = new Intent(this, PostFeedController.class);
            intent.putExtra("target_post_id", targetPostId);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        //CHECK FOR NORMAL / DEEP LINK
        Intent intent = new Intent(this, CameraActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (sourceIntent != null && Intent.ACTION_VIEW.equals(sourceIntent.getAction())) {
            android.net.Uri data = sourceIntent.getData();
            if (data != null) {
                // Existing scheme: locketbase://add_friend?uid=...
                if ("add_friend".equals(data.getHost())) {
                    String friendUid = data.getQueryParameter("uid");
                    if (friendUid != null) {
                        intent.putExtra("ADD_FRIEND_UID", friendUid);
                    }
                }
                // New scheme: https://myapp.com/add-friend/{uid}
                else if ("myapp.com".equals(data.getHost()) && "/add-friend".equals(data.getPath())) {
                     // Path is exactly /add-friend, check if there is a next segment or query param?
                     // Actually pathPrefix was /add-friend.
                     // Expected format: https://myapp.com/add-friend/USER_UID
                     java.util.List<String> segments = data.getPathSegments();
                     if (segments.size() >= 2 && "add-friend".equals(segments.get(0))) {
                         String friendUid = segments.get(1);
                         intent.putExtra("ADD_FRIEND_UID", friendUid);
                     }
                }
                // Also handle pathPrefix matching if the path is slightly different, but segments check is robust.
                else if ("myapp.com".equals(data.getHost()) && data.getPath() != null && data.getPath().startsWith("/add-friend/")) {
                    String path = data.getPath();
                    String friendUid = path.substring("/add-friend/".length());
                    if (!friendUid.isEmpty()) {
                        intent.putExtra("ADD_FRIEND_UID", friendUid);
                    }
                }
            }
        }

        startActivity(intent);
        finish();
    }
}
