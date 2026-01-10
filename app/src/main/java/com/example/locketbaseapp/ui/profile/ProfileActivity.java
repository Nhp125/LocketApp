package com.example.locketbaseapp.ui.profile;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Log;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.CloudinaryUploader;
import com.example.locketbaseapp.ui.auth.MainActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import com.example.locketbaseapp.utils.LocaleHelper;
import android.content.Context;

public class ProfileActivity extends AppCompatActivity {

    private static final int REQUEST_CODE_PICK_IMAGE = 1001;
    private static final int REQUEST_CODE_READ_PERMISSION = 2001;
    private static final String TAG = "ProfileActivity";

    private ImageView imgAvatar, imgAvatar1;
    private TextView tvUsername, btnChangeAvatar, tvNameValue, tvPhoneValue, tvEmailValue;
    private LinearLayout btnChangeNameLayout, btnChangePhoneLayout, btnChangeEmailLayout;
    private TextView btnDeleteAccount, btnLogout;
    private Switch switchChain;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private void showLanguageDialog() {
        final String[] languages = {"English", getString(R.string.language_vietnamese_default), "Español", "Français", "中文", "日本語", "한국어", "Deutsch", "Русский", "हिन्दी"};
        final String[] codes = {"en", "vi", "es", "fr", "zh", "ja", "ko", "de", "ru", "hi"};

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.change_language))
                .setItems(languages, (dialog, which) -> {
                    LocaleHelper.setLocale(this, codes[which]);
                })
                .show();
    }

    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private FirebaseFirestore firestore;
    private ProgressDialog progressDialog;

    // instance of uploader (non-static)

    private CloudinaryUploader cloudinaryUploader;
    private android.view.GestureDetector gestureDetector;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        imgAvatar = findViewById(R.id.imgAvatar);
        imgAvatar1 = findViewById(R.id.imgAvatar1);
        tvUsername = findViewById(R.id.tvUsername);
        btnChangeAvatar = findViewById(R.id.btnChangeAvatar);
        tvNameValue = findViewById(R.id.tvNameValue);
        tvPhoneValue = findViewById(R.id.tvPhoneValue);
        tvEmailValue = findViewById(R.id.tvEmailValue);
        switchChain = findViewById(R.id.switchChain);

        btnChangeNameLayout = findViewById(R.id.btnChangeName);
        btnChangePhoneLayout = findViewById(R.id.btnChangePhone);
        btnChangeEmailLayout = findViewById(R.id.btnChangeEmail);
        btnDeleteAccount = findViewById(R.id.btnDeleteAccount);
        btnLogout = findViewById(R.id.btnLogout);
        
        // Language Listener
        findViewById(R.id.btnChangeLanguage).setOnClickListener(v -> showLanguageDialog());

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();

        if (currentUser != null) {
            tvEmailValue.setText(currentUser.getEmail());
        }

        firestore = FirebaseFirestore.getInstance();

        progressDialog = new ProgressDialog(this);
        progressDialog.setCancelable(false);

        // tạo instance uploader (non-static)
        cloudinaryUploader = new CloudinaryUploader("db5k1zi2w", "unsigned_avatar");


        loadUserInfo();

        btnChangeAvatar.setOnClickListener(v -> pickImageWithPermission());
        imgAvatar.setOnClickListener(v -> pickImageWithPermission());

        btnChangeNameLayout.setOnClickListener(v ->
                showInputDialog(getString(R.string.dialog_title_name), tvNameValue.getText().toString(), this::updateName));

        btnChangePhoneLayout.setOnClickListener(v ->
                showInputDialog(getString(R.string.dialog_title_phone), tvPhoneValue.getText().toString(), this::updatePhone));

        btnChangeEmailLayout.setOnClickListener(v -> {
            Intent intent = new Intent(ProfileActivity.this, ChangeEmailActivity.class);
            intent.putExtra("currentEmail", tvEmailValue.getText().toString());
            startActivity(intent);
        });



        btnLogout.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.logout_confirm_title))
                    .setMessage(getString(R.string.logout_confirm_message))
                    .setPositiveButton(getString(R.string.logout), (dialog, which) -> {
                        // 1. Đăng xuất Firebase
                        mAuth.signOut();

                        // 2. Clear prefs
                        getSharedPreferences("MyAppPrefs", MODE_PRIVATE).edit().clear().apply();

                        // 3. Show Toast
                        Toast.makeText(this, getString(R.string.logout_success), Toast.LENGTH_SHORT).show();

                        // 4. Navigate
                        Intent intent = new Intent(ProfileActivity.this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        finish();
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        });
        btnDeleteAccount.setOnClickListener(v -> {
            if (currentUser == null) return;

            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.delete_account))
                    .setMessage(getString(R.string.delete_account_confirm))
                    .setPositiveButton(getString(R.string.delete_account), (dialog, which) -> {

                        // Hiển thị progress
                        progressDialog.setMessage(getString(R.string.deleting_account));
                        progressDialog.show();

                        // 1. Xóa dữ liệu trong Firestore
                        firestore.collection("users").document(currentUser.getUid())
                                .delete()
                                .addOnSuccessListener(aVoid -> {
                                    // 2. Xóa user FirebaseAuth
                                    currentUser.delete()
                                            .addOnSuccessListener(aVoid1 -> {
                                                progressDialog.dismiss();

                                                // 3. Xóa SharedPreferences
                                                getSharedPreferences("MyAppPrefs", MODE_PRIVATE).edit().clear().apply();

                                                Toast.makeText(ProfileActivity.this, getString(R.string.account_deleted), Toast.LENGTH_SHORT).show();

                                                // 4. Quay về MainActivity
                                                Intent intent = new Intent(ProfileActivity.this, MainActivity.class);
                                                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                                startActivity(intent);
                                                finish();
                                            })
                                            .addOnFailureListener(e -> {
                                                progressDialog.dismiss();
                                                String err = e.getMessage();
                                                if (err != null && err.contains("requires-recent-login")) {
                                                    new AlertDialog.Builder(ProfileActivity.this)
                                                            .setTitle(getString(R.string.relogin_required))
                                                            .setMessage(err)
                                                            .setPositiveButton(getString(R.string.btn_ok), null)
                                                            .show();
                                                } else {
                                                    Toast.makeText(ProfileActivity.this, getString(R.string.error_delete_account) + ": " + err, Toast.LENGTH_LONG).show();
                                                }
                                            });

                                })
                                .addOnFailureListener(e -> {
                                    progressDialog.dismiss();
                                    Toast.makeText(ProfileActivity.this, getString(R.string.error_delete_firestore) + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
                                });

                    })

                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
        });
        
        initGestureDetector();
    }
    
    private void initGestureDetector() {
        gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();

                // Swipe phải -> Quay về màn hình trước
                if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 100 && Math.abs(velocityX) > 100) {
                    if (diffX > 0) {
                        finish();
                        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean onDown(android.view.MotionEvent e) {
                return true;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(event);
        }
        return super.dispatchTouchEvent(event);
    }

    private void loadUserInfo() {
        if (currentUser == null) return;

        tvUsername.setText(currentUser.getDisplayName());
        tvNameValue.setText(currentUser.getDisplayName());
        tvEmailValue.setText(currentUser.getEmail());

        if (currentUser.getPhotoUrl() != null) {
            Glide.with(this)
                    .load(currentUser.getPhotoUrl())
                    .circleCrop()   // crop tròn
                    .into(imgAvatar);

            Glide.with(this)
                    .load(currentUser.getPhotoUrl())
                    .circleCrop()
                    .into(imgAvatar1);
        }

        firestore.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String phone = doc.getString("phone");
                        if (phone != null) tvPhoneValue.setText(phone);
                    }
                })
                .addOnFailureListener(e -> Log.w(TAG, "load phone failed", e));
    }

    private void pickImageWithPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        REQUEST_CODE_READ_PERMISSION);
                return;
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        REQUEST_CODE_READ_PERMISSION);
                return;
            }
        }
        pickImage();
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        i.setType("image/*");
        startActivityForResult(i, REQUEST_CODE_PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri imageUri = data.getData();
            if (imageUri != null) uploadAvatar(imageUri);
        }
    }

    private void uploadAvatar(Uri imageUri) {
        if (currentUser == null || imageUri == null) return;

        progressDialog.setMessage(getString(R.string.uploading_avatar));
        progressDialog.show();

        cloudinaryUploader.uploadAvatar(this, imageUri)
                .addOnSuccessListener(url -> {
                    // update Firestore
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("photoUrl", url);
                    updates.put("updatedAt", System.currentTimeMillis());

                    firestore.collection("users").document(currentUser.getUid())
                            .set(updates, SetOptions.merge())
                            .addOnSuccessListener(aVoid -> {
                                progressDialog.dismiss();
                                Glide.with(ProfileActivity.this)
                                        .load(url)
                                        .circleCrop()
                                        .into(imgAvatar);

                                Glide.with(ProfileActivity.this)
                                        .load(url)
                                        .circleCrop()
                                        .into(imgAvatar1);

                                currentUser.updateProfile(new UserProfileChangeRequest.Builder()
                                        .setPhotoUri(Uri.parse(url)).build());
                                Toast.makeText(ProfileActivity.this, getString(R.string.avatar_change_success), Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                progressDialog.dismiss();
                                Toast.makeText(ProfileActivity.this, getString(R.string.error_save_firestore) + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();
                    Toast.makeText(ProfileActivity.this, getString(R.string.error_upload) + ": " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    // dialogs
    private void showInputDialog(String title, String value, OnValueDone listener) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(value == null ? "" : value);

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton(getString(R.string.save), (d, w) -> listener.ok(input.getText().toString()))
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showEmailDialog(String value, OnValueDone listener) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setText(value == null ? "" : value);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.email))
                .setView(input)
                .setPositiveButton(getString(R.string.save), (d, w) -> listener.ok(input.getText().toString()))
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    interface OnValueDone {
        void ok(String v);
    }

    private void updateName(String v) {
        if (currentUser == null) return;
        currentUser.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(v).build());
        tvUsername.setText(v);
        tvNameValue.setText(v);

        Map<String, Object> data = new HashMap<>();
        data.put("displayName", v);
        data.put("updatedAt", System.currentTimeMillis());
        firestore.collection("users").document(currentUser.getUid()).set(data, SetOptions.merge());
    }

    private void updatePhone(String v) {
        if (currentUser == null) return;
        firestore.collection("users").document(currentUser.getUid())
                .set(Map.of("phone", v, "updatedAt", System.currentTimeMillis()), SetOptions.merge());
        tvPhoneValue.setText(v);
    }

}
