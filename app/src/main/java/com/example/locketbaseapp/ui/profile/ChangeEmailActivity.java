package com.example.locketbaseapp.ui.profile;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.locketbaseapp.R;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class ChangeEmailActivity extends AppCompatActivity {

    private EditText edtCurrentEmail, edtPassword, edtNewEmail;
    private Button btnChangeEmail;

    FirebaseAuth auth;
    FirebaseFirestore db;
    FirebaseUser user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_email);

        edtCurrentEmail = findViewById(R.id.edtCurrentEmail);
        edtPassword     = findViewById(R.id.edtPassword);
        edtNewEmail     = findViewById(R.id.edtNewEmail);
        btnChangeEmail  = findViewById(R.id.btnChangeEmail);

        auth = FirebaseAuth.getInstance();
        db   = FirebaseFirestore.getInstance();
        user = auth.getCurrentUser();

        btnChangeEmail.setOnClickListener(v -> changeEmail());
    }

    private void changeEmail() {
        String currentEmail = edtCurrentEmail.getText().toString().trim();
        String password = edtPassword.getText().toString().trim();
        String newEmail = edtNewEmail.getText().toString().trim();

        if (currentEmail.isEmpty() || password.isEmpty() || newEmail.isEmpty()) {
            Toast.makeText(this, "Hãy nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        if (user == null) {
            Toast.makeText(this, "Không tìm thấy người dùng, vui lòng đăng nhập lại.", Toast.LENGTH_SHORT).show();
            return;
        }

        // TẠO CREDENTIAL
        AuthCredential credential = EmailAuthProvider.getCredential(currentEmail, password);

        // XÁC THỰC LẠI
        user.reauthenticate(credential)
                .addOnSuccessListener(aVoid -> {
                    // Nếu xác thực thành công, tiến hành đổi email trong Firebase Auth
                    user.updateEmail(newEmail)
                            .addOnSuccessListener(aVoid1 -> {
                                // Nếu đổi email trong Auth thành công, cập nhật trong Firestore
                                db.collection("users")
                                        .document(user.getUid())
                                        .update("email", newEmail)
                                        .addOnSuccessListener(aVoid2 -> {
                                            Toast.makeText(this, "Đổi email thành công!", Toast.LENGTH_SHORT).show();
                                            finish(); // Quay về màn hình trước đó
                                        })
                                        .addOnFailureListener(e -> {
                                            // SỬA LỖI: Hiển thị lỗi cụ thể khi cập nhật Firestore
                                            Toast.makeText(this, "Lỗi cập nhật CSDL: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                        });
                            })
                            .addOnFailureListener(e -> {
                                // SỬA LỖI: Hiển thị lỗi cụ thể khi đổi email
                                Toast.makeText(this, "Lỗi đổi email: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    // SỬA LỖI: Cung cấp thông báo lỗi chi tiết hơn
                    if (e instanceof FirebaseAuthInvalidCredentialsException) {
                        Toast.makeText(this, "Sai mật khẩu hoặc email không đúng.", Toast.LENGTH_LONG).show();
                    } else if (e instanceof FirebaseAuthInvalidUserException) {
                        Toast.makeText(this, "Tài khoản không tồn tại.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Lỗi xác thực: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

}
