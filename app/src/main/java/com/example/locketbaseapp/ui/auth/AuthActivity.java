package com.example.locketbaseapp.ui.auth;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.core.content.ContextCompat;

import com.example.locketbaseapp.R;
import com.google.firebase.auth.FirebaseAuth;

public class AuthActivity extends AppCompatActivity {
    private EditText editEmail;
    private Button btnContinue;
    private ImageButton btnBack;
    private String mode;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        editEmail = findViewById(R.id.editEmail);
        btnContinue = findViewById(R.id.btnContinue);
        btnBack = findViewById(R.id.btnBack);
        auth = FirebaseAuth.getInstance();

        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "login";

        btnBack.setOnClickListener(v -> finish());

        // Khi nhập email, kích hoạt nút nếu hợp lệ
        editEmail.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean valid = s.toString().contains("@");
                btnContinue.setEnabled(valid);
                btnContinue.setBackgroundResource(valid ?
                        R.drawable.rounded_button : R.drawable.rounded_button_disabled);
            }
        });

        btnContinue.setOnClickListener(v -> {
            String email = editEmail.getText().toString().trim();

            if (email.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập email", Toast.LENGTH_SHORT).show();
                return;
            }

            if (mode.equals("login")) {
                Intent i = new Intent(this, LoginPasswordActivity.class);
                i.putExtra("email", email);
                startActivity(i);

            } else {
                auth.fetchSignInMethodsForEmail(email)
                        .addOnCompleteListener(task -> {
                            if (!task.isSuccessful()) {
                                Toast.makeText(this, "Lỗi kết nối Firebase", Toast.LENGTH_SHORT).show();
                                return;
                            }

                            boolean hasAccount = !task.getResult().getSignInMethods().isEmpty();

                            if (hasAccount) {
                                Toast.makeText(this, "Tài khoản đã tồn tại!", Toast.LENGTH_SHORT).show();
                            } else {
                                Intent i = new Intent(this, CreatePasswordActivity.class);
                                i.putExtra("email", email);
                                startActivity(i);
                            }
                        });
            }
        });
        setupTermsAndPolicyLinks();
    }

    private void setupTermsAndPolicyLinks() {
        TextView tvTerms = findViewById(R.id.tvTerms);

        String fullText = getString(R.string.auth_terms);
        String termKeyword = getString(R.string.text_terms);   
        String policyKeyword = getString(R.string.text_policy);

        SpannableString ss = new SpannableString(fullText);

        ClickableSpan termSpan = new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                openCustomTab("https://locket-base-app.netlify.app/termsofservice");
            }

            @Override
            public void updateDrawState(@NonNull TextPaint ds) {
                super.updateDrawState(ds);
                ds.setUnderlineText(false);
                ds.setColor(Color.parseColor("#FFB605"));
            }
        };

        ClickableSpan policySpan = new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                openCustomTab("https://locket-base-app.netlify.app/privacypolicy");
            }

            @Override
            public void updateDrawState(@NonNull TextPaint ds) {
                super.updateDrawState(ds);
                ds.setUnderlineText(false);
                ds.setColor(Color.parseColor("#FFB605"));
            }
        };

 
        int termStart = fullText.indexOf(termKeyword);
        int policyStart = fullText.indexOf(policyKeyword);

        if (termStart != -1) {
            ss.setSpan(termSpan, termStart, termStart + termKeyword.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        if (policyStart != -1) {
            ss.setSpan(policySpan, policyStart, policyStart + policyKeyword.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        tvTerms.setText(ss);
        tvTerms.setMovementMethod(LinkMovementMethod.getInstance());
        tvTerms.setHighlightColor(Color.TRANSPARENT);
    }

    private void openCustomTab(String url) {
        try {
            CustomTabsIntent.Builder builder = new CustomTabsIntent.Builder();
            builder.setToolbarColor(ContextCompat.getColor(this, R.color.black));

            CustomTabsIntent customTabsIntent = builder.build();
            customTabsIntent.launchUrl(this, Uri.parse(url));
        } catch (Exception e) {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        }
    }
}
