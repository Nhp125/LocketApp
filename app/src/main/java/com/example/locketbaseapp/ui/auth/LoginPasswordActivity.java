package com.example.locketbaseapp.ui.auth;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

import com.example.locketbaseapp.ui.camera.CameraActivity;
import com.example.locketbaseapp.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

public class LoginPasswordActivity extends AppCompatActivity {

    private EditText editPassword;
    private Button btnLogin, btnForgotPassword;
    private ImageButton btnBack;
    private String email;
    private FirebaseAuth auth;
    private static final String PREFS_NAME = "MyAppPrefs"; // SharedPreferences

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login_password);

        // Khởi tạo view
        editPassword = findViewById(R.id.edtPassword);
        btnLogin = findViewById(R.id.btnContinue);
        btnForgotPassword = findViewById(R.id.btnForgotPassword);
        btnBack = findViewById(R.id.btnBack);
        auth = FirebaseAuth.getInstance();

        email = getIntent().getStringExtra("email");

        // Quay lại
        btnBack.setOnClickListener(v -> finish());

        // Đăng nhập
        btnLogin.setOnClickListener(v -> {
            String password = editPassword.getText().toString().trim();

            if (password.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập mật khẩu!", Toast.LENGTH_SHORT).show();
                return;
            }

            auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {

                            // ==============================
                            //  🔥 BƯỚC QUAN TRỌNG: LƯU TOKEN FCM
                            // ==============================
                            FirebaseMessaging.getInstance().getToken()
                                    .addOnSuccessListener(token -> {
                                        String uid = FirebaseAuth.getInstance().getUid();
                                        if (uid != null) {
                                            FirebaseFirestore.getInstance()
                                                    .collection("users")
                                                    .document(uid)
                                                    .update("fcmToken", token);
                                            System.out.println("FCM TOKEN SAVED: " + token);
                                        }
                                    });

                            // ==============================
                            // 🔥 LƯU TRẠNG THÁI ĐĂNG NHẬP
                            // ==============================
                            SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                            SharedPreferences.Editor editor = sharedPreferences.edit();
                            editor.putBoolean("isLoggedIn", true); // trạng thái đăng nhập
                            editor.putString("email", email);      // lưu email
                            editor.apply();

                            Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();

                            // Chuyển sang CameraActivity (hoặc HomeActivity)
                            startActivity(new Intent(this, CameraActivity.class));
                            finishAffinity(); // kết thúc tất cả activity trước

                        } else {
                            Toast.makeText(this, "Mật khẩu hoặc email chưa đúng!", Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        // Quên mật khẩu
        btnForgotPassword.setOnClickListener(v -> {
            if (email == null || email.isEmpty()) {
                Toast.makeText(this, "Không tìm thấy email!", Toast.LENGTH_SHORT).show();
                return;
            }

            auth.sendPasswordResetEmail(email)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this,
                                    "Đã gửi email khôi phục mật khẩu đến: " + email,
                                    Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this,
                                    "Không thể gửi email. Vui lòng thử lại.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });
    }
}
