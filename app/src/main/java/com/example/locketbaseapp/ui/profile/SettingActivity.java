package com.example.locketbaseapp.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Context; // Ensure Context is imported
import com.example.locketbaseapp.utils.LocaleHelper;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.ui.auth.MainActivity;
import com.google.firebase.auth.FirebaseAuth;

public class SettingActivity extends AppCompatActivity {
    private Button btnLogOut;
    private FirebaseAuth mAuth;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState)  {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setting);
        mAuth = FirebaseAuth.getInstance();
        btnLogOut=findViewById(R.id.btnLogOut);
        btnLogOut.setOnClickListener(v -> {
            showLogoutDialog();
        });

        // Language Button
        findViewById(R.id.btnChangeLanguage).setOnClickListener(v -> showLanguageDialog());
    }

    private void showLanguageDialog() {
        final String[] languages = {"English", getString(R.string.language_vietnamese_default), "Español", "Français", "中文", "日本語", "한국어", "Deutsch", "Русский", "हिन्दी"};
        final String[] codes = {"en", "vi", "es", "fr", "zh", "ja", "ko", "de", "ru", "hi"};

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.change_language)) // Ensure this string exists in all xml files!
                .setItems(languages, (dialog, which) -> {
                    LocaleHelper.setLocale(this, codes[which]);
                })
                .show();
    }

    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.logout_confirm_title))
                .setMessage(getString(R.string.logout_confirm_message))
                .setPositiveButton(getString(R.string.logout), (dialog, which) -> {
                    logout();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }
    private void logout() {
        // Log out Firebase
        mAuth.signOut();

        Toast.makeText(this, getString(R.string.logout_success), Toast.LENGTH_SHORT).show();

        // Navigate to Login
        Intent intent = new Intent(SettingActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
