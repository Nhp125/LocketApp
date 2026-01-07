package com.example.locketbaseapp.ui.auth;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.example.locketbaseapp.R;

public class TutorialActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "MyAppPrefs";
    private static final String KEY_FIRST_RUN = "isFirstRun";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tutorial);

        Button btnFirstTime = findViewById(R.id.btnFirstTime);
        Button btnAlreadyUsed = findViewById(R.id.btnAlreadyUsed);

        btnFirstTime.setOnClickListener(v -> {
            // Mark tutorial as done
            setTutorialDone();
            
            // Set flag to show camera tutorial later
            SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            sharedPreferences.edit().putBoolean("show_camera_tutorial", true).apply();

            // Go to Register mode
            Intent intent = new Intent(TutorialActivity.this, AuthActivity.class);
            intent.putExtra("mode", "create");
            startActivity(intent);
            finish();
        });

        btnAlreadyUsed.setOnClickListener(v -> {
            // Mark tutorial as done
            setTutorialDone();
            // Go to Login mode
            Intent intent = new Intent(TutorialActivity.this, AuthActivity.class);
            intent.putExtra("mode", "login");
            startActivity(intent);
            finish();
        });
    }

    private void setTutorialDone() {
        SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean(KEY_FIRST_RUN, false);
        editor.apply();
    }
}
