package com.example.locketbaseapp.ui.camera;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.ui.feed.chat.ChatListActivity;
import com.example.locketbaseapp.ui.feed.PostFeedController;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.User;
import com.example.locketbaseapp.notification.NotificationHelper;
import com.example.locketbaseapp.ui.calendar.CalendarActivity;
import com.example.locketbaseapp.ui.components.CaptionWizardFragment;
import com.example.locketbaseapp.ui.components.FriendsBottomSheet;
import com.example.locketbaseapp.utils.ImageUtil;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import com.example.locketbaseapp.database.AppDatabase;
import com.example.locketbaseapp.model.PendingPost;
import com.example.locketbaseapp.service.PostUploadWorker;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.ExistingWorkPolicy;
import androidx.work.Constraints;
import androidx.work.NetworkType;
import com.google.gson.Gson;
import com.example.locketbaseapp.utils.LocaleHelper;
import com.example.locketbaseapp.utils.SafeContentChecker;

public class CameraActivity extends AppCompatActivity {

    // UI Components
    private EditText etCaption;
    private ImageButton btnCancel, btnChat, btnGallery, btnMagic;
    private TextView tvChatBadge; // Badge for unread messages
    private ImageButton btnCapture, btnPost, btnSwitchCamera, btnFlash, btnSetting;
    private LinearLayout btnCenterLayout, captionContainer;
    private FrameLayout cameraContainer;
    private FrameLayout cameraFrameBorder;
    private View topButtonGroup;
    private PreviewView previewView;
    private ImageView photoPreview;
    private boolean isKeyboardVisible = false;
    private TextView tvCenterLabel;
    private Button btnHistory;

    private boolean isSecureMode = false;
    private LinearLayout btnToggleSecurity;
    private ImageView ivSecurityIcon;
    private TextView tvSecurityLabel;

    // Camera & File
    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private CameraSelector cameraSelector;
    private Camera camera;
    private boolean flashEnabled = false;
    private File photoFile;

    private TextView tvLocation;

    private LinearLayout locationContainer;
    private ImageButton btnShowLocation, btnBackToCaption;


    // Permissions
    private final int REQUEST_CODE_PERMISSIONS = 1001;
    private final String[] REQUIRED_PERMISSIONS = new String[]{Manifest.permission.CAMERA};

    // Constants
    private String SUPABASE_URL;
    private String SUPABASE_KEY;
    private String BUCKET_NAME;

    // Gesture
    private android.view.GestureDetector gestureDetector;
    private TextView tvTotalPosts, tvStreak, tvMilestone;
    private FrameLayout fireAnimationLayout;
    private Button btnAudience;
    private List<String> selectedFriendIds = new ArrayList<>();

    //Censorship and validation
    private SafeContentChecker safeChecker;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);

        initViews();
        safeChecker = new SafeContentChecker(this);
        setupListeners();
        setupKeyboardListener();

        SUPABASE_URL = getString(R.string.SUPABASE_URL);
        SUPABASE_KEY = getString(R.string.SUPABASE_KEY);
        BUCKET_NAME = getString(R.string.BUCKET_NAME);

        cameraExecutor = Executors.newSingleThreadExecutor();
        cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;



        // Kiểm tra Intent: Nếu có ảnh từ Gallery/Edit thì xử lý, ngược lại bật Camera
        if (!handlePostIntent(getIntent())) {
            if (allPermissionsGranted()) {
                startCamera();
            } else {
                ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS);
            }
        }
        initGestureDetector();
        initGestureDetector();
        checkForAddFriendIntent();
        fetchLocation();

        checkTutorial();
    }

    private void checkTutorial() {
        android.content.SharedPreferences prefs = getSharedPreferences("MyAppPrefs", MODE_PRIVATE);
        boolean showTutorial = prefs.getBoolean("show_camera_tutorial", false);

        if (showTutorial) {
            showTutorialOverlay();
        }
    }

    private void showTutorialOverlay() {
        // Create root layout for overlay
        FrameLayout rootLayout = findViewById(android.R.id.content);
        
        View overlayView = getLayoutInflater().inflate(R.layout.overlay_tutorial, rootLayout, false);
        rootLayout.addView(overlayView);

        ImageView ivTutorialImage = overlayView.findViewById(R.id.ivTutorialImage);
        TextView tvTitle = overlayView.findViewById(R.id.tvTitle);
        Button btnNext = overlayView.findViewById(R.id.btnNext);

        // State 1: Image 1
        ivTutorialImage.setImageResource(R.drawable.tutorial1);
        tvTitle.setText(getString(R.string.tutorial_title_1));
        btnNext.setText(getString(R.string.tutorial_btn_next));

        btnNext.setOnClickListener(v -> {
            // State 2: Image 2
            ivTutorialImage.setImageResource(R.drawable.tutorial2);
            tvTitle.setText(getString(R.string.tutorial_title_2));
            btnNext.setText(getString(R.string.tutorial_btn_start));
            
            btnNext.setOnClickListener(v2 -> {
                // Remove overlay
                rootLayout.removeView(overlayView);
                
                // Update pref
                getSharedPreferences("MyAppPrefs", MODE_PRIVATE)
                        .edit()
                        .putBoolean("show_camera_tutorial", false)
                        .apply();
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (allPermissionsGranted()) {
                // Nếu người dùng vừa đồng ý -> Bật camera ngay
                startCamera();
            } else {
                Toast.makeText(this, getString(R.string.camera_permission_required), Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handlePostIntent(intent);
    }

    // --- LOGIC NHẬN ẢNH TỪ GALLERY/EDIT ---

    private boolean handlePostIntent(Intent intent) {
        if (intent == null) return false;

        if (intent.hasExtra(ImageDetailActivity.EXTRA_POST_IMAGE_URI)) {
            String uriString = intent.getStringExtra(ImageDetailActivity.EXTRA_POST_IMAGE_URI);
            if (uriString != null) {
                new Thread(() -> {
                    try {
                        // Tạo file đích trong cache
                        File destFile = new File(getCacheDir(), "temp_post_" + System.currentTimeMillis() + ".jpg");

                        // Copy dữ liệu từ URI sang file (Bypass lỗi quyền hạn của Glide)
                        copyUriToFile(Uri.parse(uriString), destFile);

                        this.photoFile = destFile;
                        runOnUiThread(this::updateUIForReviewMode);
                    } catch (Exception e) {
                        e.printStackTrace();
                        runOnUiThread(() -> {
                            Toast.makeText(this, getString(R.string.error_process_image) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            if (allPermissionsGranted()) startCamera();
                        });
                    }
                }).start();
                return true;
            }
        }
        return false;
    }

    // Hàm copy file thủ công để tránh lỗi Glide load content://
    private void copyUriToFile(Uri sourceUri, File destFile) throws IOException {
        try (InputStream inputStream = getContentResolver().openInputStream(sourceUri);
             OutputStream outputStream = new FileOutputStream(destFile)) {

            if (inputStream == null) throw new IOException("Không thể đọc URI");

            byte[] buffer = new byte[1024];
            int length;
            while ((length = inputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, length);
            }
        }
    }

    // Chuyển đổi giao diện sang chế độ Đăng bài (Review Mode)
    private void updateUIForReviewMode() {
        if (photoFile == null || !photoFile.exists()) return;

        try {
            // Tắt camera để tránh xung đột tài nguyên
            ProcessCameraProvider cameraProvider = ProcessCameraProvider.getInstance(this).get();
            cameraProvider.unbindAll();
            camera=null;
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Ẩn UI Camera
        btnCapture.setVisibility(View.GONE);
        btnFlash.setVisibility(View.GONE);
        btnSwitchCamera.setVisibility(View.GONE);
        btnGallery.setVisibility(View.GONE);
        btnHistory.setVisibility(View.GONE); 
        btnAudience.setVisibility(View.VISIBLE);
        findViewById(R.id.statsLayout).setVisibility(View.GONE);
        // Hiện UI Đăng bài
        btnPost.setVisibility(View.VISIBLE);
        btnCancel.setVisibility(View.VISIBLE);
        captionContainer.setVisibility(View.VISIBLE);
        photoPreview.setVisibility(View.VISIBLE);

        // Load ảnh vào Preview (Dùng override để fix lỗi dimension)
        Glide.with(this)
                .load(photoFile)
                .override(com.bumptech.glide.request.target.Target.SIZE_ORIGINAL)
                .into(photoPreview);

        etCaption.requestFocus();
    }

    // --- UPLOAD LOGIC ---

    private void uploadPhoto(File fileToUpload) {
        if (fileToUpload == null || !fileToUpload.exists()) {
            runOnUiThread(() -> Toast.makeText(this, getString(R.string.error_no_image), Toast.LENGTH_SHORT).show());
            return;
        }
        btnPost.setEnabled(false);
        String finalCaption;

        if (locationContainer.getVisibility() == View.VISIBLE) {
            finalCaption = tvLocation.getText().toString().trim();
        } else {
            finalCaption = etCaption.getText().toString().trim();
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // 1. Resolve Visible List (Async)
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users").document(currentUserId).collection("friends")
                .get()
                .addOnSuccessListener(friendsSnapshot -> {
                    List<String> visibleTo = new ArrayList<>();
                    if (selectedFriendIds.isEmpty()) {
                        for (DocumentSnapshot friendDoc : friendsSnapshot.getDocuments()) {
                            visibleTo.add(friendDoc.getId());
                        }
                    } else {
                        visibleTo.addAll(selectedFriendIds);
                    }
                    visibleTo.add(currentUserId);

                    // 2. Save to Local DB (Queue)
                    cameraExecutor.execute(() -> {
                        try {
                            String visibleToJson = new Gson().toJson(visibleTo);
                            PendingPost post = new PendingPost(
                                    fileToUpload.getAbsolutePath(),
                                    finalCaption,
                                    visibleToJson,
                                    isSecureMode,
                                    System.currentTimeMillis()
                            );
                            
                            AppDatabase.getDatabase(this).pendingPostDao().insert(post);

                            // 3. Trigger Worker
                            OneTimeWorkRequest uploadWork = new OneTimeWorkRequest.Builder(PostUploadWorker.class)
                                    .setConstraints(new Constraints.Builder()
                                            .setRequiredNetworkType(NetworkType.CONNECTED)
                                            .build())
                                    .build();

                            WorkManager.getInstance(this).enqueueUniqueWork(
                                    "PostUpload",
                                    ExistingWorkPolicy.APPEND, // Append to keep order
                                    uploadWork
                            );

                            runOnUiThread(() -> {
                                Toast.makeText(this, getString(R.string.posting_offline), Toast.LENGTH_SHORT).show();
                                resetUI();
                                // Optimistically update Streak? Maybe later.
                            });

                        } catch (Exception e) {
                            e.printStackTrace();
                            runOnUiThread(() -> {
                                Toast.makeText(this, getString(R.string.error_save_offline) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                btnPost.setEnabled(true);
                            });
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    runOnUiThread(() -> {
                        Toast.makeText(this, getString(R.string.error_connect_friends) + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
                        btnPost.setEnabled(true);
                    });
                });
    }

    // --- CAMERA CONTROL ---

    private void takePhoto() {
        if (imageCapture == null) return;
        photoFile = new File(getCacheDir(), "capture_" + System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        if (flashEnabled && camera != null) camera.getCameraControl().enableTorch(true);
        
        // Kiểm tra xem có đang dùng camera trước không
        boolean isFrontCamera = (cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA);

        imageCapture.takePicture(outputOptions, cameraExecutor, new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                // Nếu là camera trước, mirror ảnh
                if (isFrontCamera) {
                    mirrorImage(photoFile);
                }
                
                runOnUiThread(() -> {
                    if (camera != null) camera.getCameraControl().enableTorch(false);
                    flashEnabled = false;
                    btnFlash.setActivated(false);

                    // Chuyển sang chế độ Review ngay khi chụp xong
                    updateUIForReviewMode();
                });
            }
            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                runOnUiThread(() -> {
                    Toast.makeText(CameraActivity.this, getString(R.string.error_capture) + ": " + exception.getMessage(), Toast.LENGTH_SHORT).show();
                    if (camera != null) camera.getCameraControl().enableTorch(false);
                });
            }
        });
    }
    
    private void mirrorImage(File imageFile) {
        try {
            // Đọc ảnh gốc
            Bitmap original = BitmapFactory.decodeFile(imageFile.getAbsolutePath());
            if (original == null) return;
            
            // Tạo matrix để lật ngang (mirror)
            Matrix matrix = new Matrix();
            matrix.preScale(-1.0f, 1.0f); // Lật theo chiều ngang
            
            // Tạo bitmap mới đã mirror
            Bitmap mirrored = Bitmap.createBitmap(original, 0, 0, original.getWidth(), original.getHeight(), matrix, true);
            
            // Lưu lại file
            java.io.FileOutputStream out = new java.io.FileOutputStream(imageFile);
            mirrored.compress(Bitmap.CompressFormat.JPEG, 95, out);
            out.flush();
            out.close();
            
            // Giải phóng bộ nhớ
            original.recycle();
            mirrored.recycle();
        } catch (Exception e) {
            Log.e("CameraActivity", "Lỗi mirror ảnh: " + e.getMessage());
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                cameraProvider.unbindAll();
                Preview preview = new Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                int rotation = getWindowManager().getDefaultDisplay().getRotation();
                imageCapture = new ImageCapture.Builder()
                        .setTargetRotation(rotation)
                        .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                        .build();

                camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
            } catch (Exception e) {
                Log.e("CameraActivity", "Lỗi khởi động camera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void resetUI() {
        // Reset về trạng thái Camera
        photoPreview.setVisibility(View.GONE);
        btnPost.setVisibility(View.GONE);
        btnCancel.setVisibility(View.GONE);
        captionContainer.setVisibility(View.GONE);
        locationContainer.setVisibility(View.GONE);
        etCaption.setText("");
        findViewById(R.id.statsLayout).setVisibility(View.VISIBLE); 
        btnAudience.setVisibility(View.GONE);
        btnCapture.setVisibility(View.VISIBLE);
        btnFlash.setVisibility(View.VISIBLE);
        btnSwitchCamera.setVisibility(View.VISIBLE);
        btnGallery.setVisibility(View.VISIBLE);
        previewView.setVisibility(View.VISIBLE);
        btnHistory.setVisibility(View.VISIBLE);
        btnPost.setEnabled(true);
        isSecureMode=false;
        ivSecurityIcon.setImageResource(R.drawable.ic_shield_off);
        ivSecurityIcon.setColorFilter(android.graphics.Color.parseColor("#80FFFFFF"));
        tvSecurityLabel.setTextColor(android.graphics.Color.parseColor("#80FFFFFF"));

        if (allPermissionsGranted()) startCamera();
    }

    private void switchCamera() {
        cameraSelector = (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
                ? CameraSelector.DEFAULT_FRONT_CAMERA
                : CameraSelector.DEFAULT_BACK_CAMERA;
        startCamera();
    }

    private void toggleFlash() {
        flashEnabled = !flashEnabled;
        btnFlash.setActivated(flashEnabled);
        Toast.makeText(this, getString(flashEnabled ? R.string.flash_on : R.string.flash_off), Toast.LENGTH_SHORT).show();
    }

    // --- SETUP VIEW & LISTENERS ---

    private void initViews() {
        etCaption = findViewById(R.id.etCaption);
        btnSetting = findViewById(R.id.btnSettings);
        btnCancel = findViewById(R.id.btnCancel);
        btnCenterLayout = findViewById(R.id.btnCenterLayout);
        tvCenterLabel = findViewById(R.id.tvCenterLabel);
        cameraContainer = findViewById(R.id.cameraFrameContainer);
        cameraFrameBorder = findViewById(R.id.cameraFrameBorder);
        topButtonGroup = findViewById(R.id.topButtonGroup);
        previewView = findViewById(R.id.previewView);
        photoPreview = findViewById(R.id.photoPreview);
        btnCapture = findViewById(R.id.btnCapture);
        btnPost = findViewById(R.id.btnPost);
        btnSwitchCamera = findViewById(R.id.btnSwitchCamera);
        btnFlash = findViewById(R.id.btnFlash);
        btnGallery = findViewById(R.id.btnGallery);
        btnHistory = findViewById(R.id.btnHistory);
        btnChat = findViewById(R.id.btnChat);
        captionContainer = findViewById(R.id.captionContainer);
        btnMagic = findViewById(R.id.btnMagic);
        tvLocation = findViewById(R.id.tvLocation);
        locationContainer = findViewById(R.id.locationContainer);
        btnShowLocation = findViewById(R.id.btnShowLocation);
        btnBackToCaption = findViewById(R.id.btnBackToCaption);
        tvTotalPosts = findViewById(R.id.tvTotalPosts);
        tvStreak = findViewById(R.id.tvStreak);
        fireAnimationLayout = findViewById(R.id.fireAnimationLayout);
        tvMilestone = findViewById(R.id.tvMilestone);
        btnAudience = findViewById(R.id.btnAudience);
        btnToggleSecurity = findViewById(R.id.btnToggleSecurity);
        ivSecurityIcon = findViewById(R.id.ivSecurityIcon);
        tvSecurityLabel = findViewById(R.id.tvSecurityLabel);
        tvChatBadge = findViewById(R.id.tvChatBadge);
    }

    private void setupKeyboardListener() {
        View rootView = findViewById(android.R.id.content);
        
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int keyboardHeight = imeInsets.bottom;
            
            if (keyboardHeight > 0) {
                // Keyboard đang hiện
                if (!isKeyboardVisible) {
                    isKeyboardVisible = true;
                    
                    // Tính toán: lấy vị trí bottom của khung ảnh
                    int[] location = new int[2];
                    cameraFrameBorder.getLocationOnScreen(location);
                    int frameBottom = location[1] + cameraFrameBorder.getHeight();
                    
                    // Lấy chiều cao màn hình
                    int screenHeight = getResources().getDisplayMetrics().heightPixels;
                    int keyboardTop = screenHeight - keyboardHeight;
                    
                    // Tính overlap (phần keyboard che khung)
                    float overlap = frameBottom - keyboardTop;
                    if (overlap > 0) {
                        float translateY = -(overlap + 40); // +40dp buffer
                        // Animate cả khung ảnh và header lên cùng lúc
                        cameraFrameBorder.animate()
                                .translationY(translateY)
                                .setDuration(250)
                                .start();
                        topButtonGroup.animate()
                                .translationY(translateY)
                                .setDuration(250)
                                .start();
                    }
                }
            } else {
                // Keyboard ẩn
                if (isKeyboardVisible) {
                    isKeyboardVisible = false;
                    cameraFrameBorder.animate()
                            .translationY(0)
                            .setDuration(250)
                            .start();
                    topButtonGroup.animate()
                            .translationY(0)
                            .setDuration(250)
                            .start();
                }
            }
            
            return insets;
        });
    }

    private void setupListeners() {
        btnSetting.setOnClickListener(v -> {
            Intent intent = new Intent(this, CalendarActivity.class);
            startActivity(intent);
        });
        btnCancel.setOnClickListener(v -> resetUI());

        btnCenterLayout.setOnClickListener(v -> {
            FriendsBottomSheet bottomSheet = new FriendsBottomSheet();
            bottomSheet.setOnDismissListener(() -> fetchFriendCount());
            bottomSheet.show(getSupportFragmentManager(), "FriendsBottomSheet");
        });

        btnGallery.setOnClickListener(v -> startActivity(new Intent(this, GalleryActivity.class)));
        btnHistory.setOnClickListener(v -> openHistory());
        btnChat.setOnClickListener(v -> openChatList());

        btnPost.setOnClickListener(v -> {
            if (photoFile == null || !photoFile.exists()) {
                Toast.makeText(this, getString(R.string.error_no_image), Toast.LENGTH_SHORT).show();
                return;
            }

            // Caption check
            String currentCaption;
            if (locationContainer.getVisibility() == View.VISIBLE) {
                currentCaption = tvLocation.getText().toString().trim();
            } else {
                currentCaption = etCaption.getText().toString().trim();
            }

            if (!safeChecker.isTextSafe(currentCaption)) {
                Toast.makeText(this, getString(R.string.caption_error_bad_words), Toast.LENGTH_LONG).show();
                etCaption.setError(getString(R.string.caption_error_community_standards));
                return;
            }

            // Check image content
            btnPost.setEnabled(false);
            Toast.makeText(this, getString(R.string.msg_checking_content), Toast.LENGTH_SHORT).show();

            new Thread(() -> {
                try {
                    // Resize
                    Bitmap bitmapCheck = ImageUtil.getResizedBitmapFromFile(photoFile);

                    if (bitmapCheck == null) {
                        throw new Exception("Cannot decode bitmap");
                    }

                    // Check NSFW/Gore
                    boolean isNSFW = safeChecker.isImageNSFW(bitmapCheck);
                    boolean isGore = safeChecker.isImageGore(bitmapCheck);

                    // Update UI (Success)
                    runOnUiThread(() -> {
                        if (isNSFW) {
                            showViolationDialog(getString(R.string.title_violation_nsfw), getString(R.string.msg_violation_nsfw));
                            btnPost.setEnabled(true);
                        } else if (isGore) {
                            showViolationDialog(getString(R.string.title_violation_gore), getString(R.string.msg_violation_gore));
                            btnPost.setEnabled(true);
                        } else {
                            // SAFE -> UPLOAD
                            uploadPhoto(photoFile);
                        }
                    });

                } catch (Exception e) {
                    e.printStackTrace();
                    Log.e("LocketContentCheck", "Error checking content: " + e.getMessage());

                    runOnUiThread(() -> {
                        Toast.makeText(this, getString(R.string.error_moderation, e.getMessage()), Toast.LENGTH_LONG).show();
                        btnPost.setEnabled(true);
                    });
                }
            }).start();
        });
        btnCapture.setOnClickListener(v -> takePhoto());
        btnSwitchCamera.setOnClickListener(v -> switchCamera());
        btnFlash.setOnClickListener(v -> toggleFlash());
        btnAudience.setOnClickListener(v -> showAudienceDialog());
        btnMagic.setOnClickListener(v -> {
            if (photoFile == null || !photoFile.exists()) {
                Toast.makeText(this, getString(R.string.no_image_yet), Toast.LENGTH_SHORT).show();
                return;
            }
            Bitmap bitmapForAI = ImageUtil.getResizedBitmapFromFile(photoFile);
            if (bitmapForAI != null) {
                CaptionWizardFragment wizardFragment = new CaptionWizardFragment(bitmapForAI, caption -> {
                    etCaption.setText(caption);
                    etCaption.setSelection(etCaption.getText().length());
                });
                wizardFragment.show(getSupportFragmentManager(), "CaptionWizard");
            }
        });
        btnShowLocation.setOnClickListener(v -> {
            // Ẩn caption, hiện location
            captionContainer.setVisibility(View.GONE);
            locationContainer.setVisibility(View.VISIBLE);

            // Lấy vị trí bằng BigDataCloud
            fetchLocation();
        });

        btnBackToCaption.setOnClickListener(v -> {
            // Ẩn location, hiện caption
            locationContainer.setVisibility(View.GONE);
            captionContainer.setVisibility(View.VISIBLE);

        });

        btnToggleSecurity.setOnClickListener(v -> {
            isSecureMode = !isSecureMode; // Đảo trạng thái

            if (isSecureMode) {
                //Security ON
                ivSecurityIcon.setImageResource(R.drawable.ic_shield_on);
                ivSecurityIcon.setColorFilter(android.graphics.Color.parseColor("#FFD700"));
                tvSecurityLabel.setTextColor(android.graphics.Color.parseColor("#FFD700"));
                tvSecurityLabel.setText(getString(R.string.screenshot_prevention_on));

                v.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
            } else {
                // Security OFF
                ivSecurityIcon.setImageResource(R.drawable.ic_shield_off);
                ivSecurityIcon.setColorFilter(android.graphics.Color.parseColor("#80FFFFFF"));
                tvSecurityLabel.setTextColor(android.graphics.Color.parseColor("#80FFFFFF"));
                tvSecurityLabel.setText(getString(R.string.screenshot_prevention_title));
            }
        });
    }

    // --- UTILS / SOCIAL / GESTURE ---

    private void checkForAddFriendIntent() {
        if (getIntent().hasExtra("ADD_FRIEND_UID")) {
            String friendUid = getIntent().getStringExtra("ADD_FRIEND_UID");
            showAddFriendDialog(friendUid);
            getIntent().removeExtra("ADD_FRIEND_UID");
        }
    }

    private void showAddFriendDialog(String friendUid) {
        if (friendUid == null || friendUid.isEmpty()) return;
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        if (friendUid.equals(FirebaseAuth.getInstance().getCurrentUser().getUid())) {
            Toast.makeText(this, getString(R.string.error_self_friend), Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseFirestore.getInstance().collection("users").document(friendUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        String name = user != null && user.displayName != null ? user.displayName : getString(R.string.user_label);

                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(getString(R.string.connect))
                                .setMessage(getString(R.string.share_message) + " " + name + "?")
                                .setPositiveButton(getString(R.string.send), (dialog, which) -> sendFriendRequest(friendUid))
                                .setNegativeButton(getString(R.string.cancel), null)
                                .show();
                    } else {
                        Toast.makeText(this, getString(R.string.user_not_exist), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void sendFriendRequest(String targetUid) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("users").document(currentUserId).get().addOnSuccessListener(mySnapshot -> {
            User me = mySnapshot.toObject(User.class);
            if (me != null) {
                me.uid = currentUserId;
                db.collection("users").document(targetUid).collection("friendRequests").document(currentUserId).set(me)
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(this, getString(R.string.invitation_sent), Toast.LENGTH_SHORT).show();
                        });
            }
        });
    }

    private void fetchFriendCount() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore.getInstance().collection("users")
                .document(userId)
                .collection("friends")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    int count = queryDocumentSnapshots.size();
                    tvCenterLabel.setText(getString(R.string.friends_count, count));
                });
    }

    private void updateActiveStatus(boolean isOnline) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        Map<String, Object> updates = new HashMap<>();
        updates.put("lastActive", FieldValue.serverTimestamp());
        updates.put("isOnline", isOnline);
        FirebaseFirestore.getInstance().collection("users").document(userId).update(updates);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateActiveStatus(true);
        fetchFriendCount();
        fetchUserStats();
        loadUnreadBadge();  // Load unread message badge

        // Trigger update Widget everytime app is on
        androidx.work.OneTimeWorkRequest updateRequest =
                new androidx.work.OneTimeWorkRequest.Builder(com.example.locketbaseapp.service.FetchWidgetImagesWorker.class)
                        .setConstraints(new androidx.work.Constraints.Builder()
                                .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                        .build();

        androidx.work.WorkManager.getInstance(this).enqueueUniqueWork(
                "LocketWidgetInstantUpdate",
                androidx.work.ExistingWorkPolicy.REPLACE,
                updateRequest);
    }

    @Override
    protected void onPause() {
        super.onPause();
        updateActiveStatus(false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
    }

    private void initGestureDetector() {
        gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();

                if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 100 && Math.abs(velocityX) > 100) {
                    if (diffX > 0) {
                        // Swipe phải -> Calendar
                        openCalendar();
                        return true;
                    } else {
                        // Swipe trái -> Chat
                        openChatList();
                        return true;
                    }
                } else if (Math.abs(diffY) > Math.abs(diffX) && Math.abs(diffY) > 100 && Math.abs(velocityY) > 100) {
                    if (diffY < 0) {
                        // Swipe lên -> History
                        openHistory();
                        return true;
                    }
                }
                return false;
            }
            @Override
            public boolean onDown(MotionEvent e) { return true; }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(event);
        }
        return super.dispatchTouchEvent(event);
    }

    private void openChatList() {
        startActivity(new Intent(this, ChatListActivity.class));
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }

    /**
     * Load unread message badge count.
     * Counts how many conversations have unread messages.
     */
    private void loadUnreadBadge() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        
        FirebaseFirestore.getInstance().collection("chats")
            .whereArrayContains("participants", currentUserId)
            .get()
            .addOnSuccessListener(chatsSnapshot -> {
                final int[] unreadConversations = {0};
                final int[] completedQueries = {0};
                int totalChats = chatsSnapshot.size();
                
                if (totalChats == 0) {
                    updateBadge(0);
                    return;
                }
                
                for (DocumentSnapshot chatDoc : chatsSnapshot.getDocuments()) {
                    String chatId = chatDoc.getId();
                    
                    // Get recent messages and filter in code
                    FirebaseFirestore.getInstance()
                        .collection("chats").document(chatId).collection("messages")
                        .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                        .limit(20)  // Check last 20 messages
                        .get()
                        .addOnSuccessListener(messagesSnapshot -> {
                            boolean hasUnread = false;
                            for (DocumentSnapshot msgDoc : messagesSnapshot.getDocuments()) {
                                String senderId = msgDoc.getString("senderId");
                                Boolean isRead = msgDoc.getBoolean("isRead");
                                
                                // Check if message from friend is unread
                                if (senderId != null && !senderId.equals(currentUserId)) {
                                    if (isRead == null || !isRead) {
                                        hasUnread = true;
                                        break;
                                    }
                                }
                            }
                            
                            if (hasUnread) {
                                unreadConversations[0]++;
                            }
                            completedQueries[0]++;
                            
                            if (completedQueries[0] >= totalChats) {
                                Log.d("CameraActivity", "Total unread conversations: " + unreadConversations[0]);
                                updateBadge(unreadConversations[0]);
                            }
                        })
                        .addOnFailureListener(e -> {
                            completedQueries[0]++;
                            if (completedQueries[0] >= totalChats) {
                                updateBadge(unreadConversations[0]);
                            }
                        });
                }
            });
    }
    
    private void updateBadge(int count) {
        runOnUiThread(() -> {
            if (tvChatBadge != null) {
                if (count > 0) {
                    tvChatBadge.setVisibility(View.VISIBLE);
                    tvChatBadge.setText(count > 99 ? "99+" : String.valueOf(count));
                } else {
                    tvChatBadge.setVisibility(View.GONE);
                }
            }
        });
    }

    private void openHistory() {
        startActivity(new Intent(this, PostFeedController.class));
        overridePendingTransition(R.anim.slide_in_bottom, R.anim.slide_out_top);
    }

    private void openCalendar() {
        startActivity(new Intent(this, CalendarActivity.class));
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    private boolean allPermissionsGranted() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED)
                return false;
        }
        return true;
    }


    private void fetchLocation() {
        LocationManager locationManager =
                (LocationManager) getSystemService(LOCATION_SERVICE);

        if (
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED &&
                        ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                                != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    2000
            );
            return;
        }

        Location location = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);

        if (location == null) {
            tvLocation.setText(getString(R.string.error_location_unavailable));
            return;
        }

        double lat = location.getLatitude();
        double lon = location.getLongitude();

        new Thread(() -> {
            try {
                OkHttpClient client = new OkHttpClient();

                String url = "https://api.bigdatacloud.net/data/reverse-geocode-client"
                        + "?latitude=" + lat
                        + "&longitude=" + lon
                        + "&localityLanguage=vi";

                Request request = new Request.Builder()
                        .url(url)
                        .get()
                        .build();

                Response response = client.newCall(request).execute();
                String json = response.body().string();

                JSONObject obj = new JSONObject(json);
                String locality = obj.optString("locality");
                String city = obj.optString("city");

                String locationText = locality + ", " + city ;

                runOnUiThread(() -> tvLocation.setText(locationText));

            } catch (Exception e) {
                runOnUiThread(() ->
                        tvLocation.setText(getString(R.string.error_api) + ": " + e.getMessage()));
            }
        }).start();
    }
    private void fetchUserStats() {
    if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
    String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
    
    // Lấy thông tin Streak
    FirebaseFirestore.getInstance().collection("users").document(uid)
        .addSnapshotListener((doc, e) -> {
            if (doc != null && doc.exists()) {
                User user = doc.toObject(User.class);
                if (user != null) {
                    // Logic kiểm tra chuỗi lửa:
                    // Nếu ngày đăng cuối cùng < hôm qua -> Chuỗi đã đứt -> Hiển thị 0
                    int displayStreak = user.streak;
                    
                    if (user.lastPostDate != null) {
                        java.util.Calendar now = java.util.Calendar.getInstance();
                        java.util.Calendar last = java.util.Calendar.getInstance();
                        last.setTime(user.lastPostDate.toDate());
                        
                        // Check if SAME DAY (Today)
                        boolean isToday = now.get(java.util.Calendar.YEAR) == last.get(java.util.Calendar.YEAR) &&
                                          now.get(java.util.Calendar.DAY_OF_YEAR) == last.get(java.util.Calendar.DAY_OF_YEAR);
                                          
                        // Check if CONSECUTIVE DAY (Yesterday)
                        last.add(java.util.Calendar.DAY_OF_YEAR, 1);
                        boolean isYesterday = now.get(java.util.Calendar.YEAR) == last.get(java.util.Calendar.YEAR) &&
                                              now.get(java.util.Calendar.DAY_OF_YEAR) == last.get(java.util.Calendar.DAY_OF_YEAR);
                                              
                        if (!isToday && !isYesterday) {
                            displayStreak = 0; // Đã đứt chuỗi
                        }
                    } else {
                         displayStreak = 0;
                    }
                    
                    tvStreak.setText(displayStreak + " 🔥");
                }
            }
        });
    // Đếm tổng số bài (Locket count)
    FirebaseFirestore.getInstance().collection("posts")
        .whereEqualTo("userId", uid)
        .get()
        .addOnSuccessListener(snaps -> {
            tvTotalPosts.setText(snaps.size() + " locket");
        });
    }
    private void updateStreak(String userId) {
    FirebaseFirestore db = FirebaseFirestore.getInstance();
    com.google.firebase.firestore.DocumentReference userRef = db.collection("users").document(userId);
    db.runTransaction(transaction -> {
        DocumentSnapshot snapshot = transaction.get(userRef);
        User user = snapshot.toObject(User.class);
        if (user == null) return null;
        java.util.Calendar now = java.util.Calendar.getInstance();
        java.util.Calendar last = java.util.Calendar.getInstance();
        
        if (user.lastPostDate != null) {
            last.setTime(user.lastPostDate.toDate());
        } else {
            last.setTimeInMillis(0);
        }
        boolean isToday = isSameDay(now, last);
        boolean isYesterday = isConsecutiveDay(now, last);
        int newStreak = user.streak;
        if (isToday) {
            // Đã đăng rồi -> Không đổi streak
        } else if (isYesterday) {
            newStreak++; // Tăng chuỗi
            checkMilestoneDisplay(newStreak); // Kiểm tra hoạt ảnh
        } else {
            newStreak = 1; // Mất chuỗi -> Reset
        }
        transaction.update(userRef, "streak", newStreak);
        transaction.update(userRef, "lastPostDate", FieldValue.serverTimestamp());
        return null;
    });
    }
    private boolean isSameDay(java.util.Calendar cal1, java.util.Calendar cal2) {
    return cal1.get(java.util.Calendar.YEAR) == cal2.get(java.util.Calendar.YEAR) &&
            cal1.get(java.util.Calendar.DAY_OF_YEAR) == cal2.get(java.util.Calendar.DAY_OF_YEAR);
    }
    private boolean isConsecutiveDay(java.util.Calendar now, java.util.Calendar last) {
    // Đơn giản hoá: Nếu last là ngày hôm qua
    last.add(java.util.Calendar.DAY_OF_YEAR, 1);
    return isSameDay(now, last);
    }
    private void checkMilestoneDisplay(final int streak) {
    // Các mốc: 10, 100, 200...
    if (streak == 10 || streak == 100 || streak == 200 || streak == 500) {
        runOnUiThread(() -> {
            tvMilestone.setText(getString(R.string.streak_congrats, streak));
            fireAnimationLayout.setVisibility(View.VISIBLE);
            
            // Tự động ẩn sau 3 giây
            new android.os.Handler().postDelayed(() -> {
                fireAnimationLayout.setVisibility(View.GONE);
            }, 3000);
        });
    }
    }
    private void showAudienceDialog() {
    FirebaseFirestore.getInstance().collection("users").document(FirebaseAuth.getInstance().getCurrentUser().getUid())
        .collection("friends").get().addOnSuccessListener(snapshots -> {
            
            List<String> names = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            boolean[] checkedItems = new boolean[snapshots.size()];
            
            int i = 0;
            for (DocumentSnapshot doc : snapshots) {
                names.add(doc.getString("displayName"));
                ids.add(doc.getId());
                // Check xem previously selected chưa
                if (selectedFriendIds.contains(doc.getId())) {
                    checkedItems[i] = true;
                }
                i++;
            }
            new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.select_audience))
                .setMultiChoiceItems(names.toArray(new String[0]), checkedItems, (dialog, which, isChecked) -> {
                    String id = ids.get(which);
                    if (isChecked) {
                        if (!selectedFriendIds.contains(id)) selectedFriendIds.add(id);
                    } else {
                        selectedFriendIds.remove(id);
                    }
                })
                .setPositiveButton(getString(R.string.done), (dialog, which) -> {
                    if (selectedFriendIds.isEmpty()) btnAudience.setText(getString(R.string.all));
                    else btnAudience.setText(getString(R.string.friends_selected_count, selectedFriendIds.size()));
                })
                .show();
        });
    }
    private void showViolationDialog(String title, String message) {
        if (isFinishing()) return; // Kiểm tra an toàn để tránh crash nếu activity đã đóng

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(getString(R.string.btn_understood), (dialog, which) -> {
                    dialog.dismiss();
                })
                .setCancelable(false)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }
}