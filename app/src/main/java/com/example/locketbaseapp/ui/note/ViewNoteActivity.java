package com.example.locketbaseapp.ui.note;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.google.android.material.imageview.ShapeableImageView;

public class ViewNoteActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_view_note);

        // UI Elements
        ShapeableImageView imgHeaderAvatar = findViewById(R.id.imgHeaderAvatar);
        TextView tvHeaderName = findViewById(R.id.tvHeaderName);
        TextView tvHeaderTime = findViewById(R.id.tvHeaderTime);
        ImageButton btnClose = findViewById(R.id.btnClose);
        TextView tvFullNote = findViewById(R.id.tvFullNote);
        ShapeableImageView imgMainAvatar = findViewById(R.id.imgMainAvatar);
        ProgressBar progressBar = findViewById(R.id.progressBar);

        // Get Data
        String friendName = getIntent().getStringExtra("friendName");
        String friendPhoto = getIntent().getStringExtra("friendPhoto");
        String noteContent = getIntent().getStringExtra("noteContent");
        long noteTimestamp = getIntent().getLongExtra("noteTimestamp", 0);

        // Bind Data
        tvHeaderName.setText(friendName != null ? friendName : "Unknown");
        tvFullNote.setText(noteContent != null ? noteContent : "");

        if (friendPhoto != null) {
            Glide.with(this).load(friendPhoto).into(imgHeaderAvatar);
            Glide.with(this).load(friendPhoto).into(imgMainAvatar);
        }

        if (noteTimestamp > 0) {
            long diff = System.currentTimeMillis() - noteTimestamp;
            tvHeaderTime.setText(getTimeAgo(diff));
        } else {
            tvHeaderTime.setVisibility(android.view.View.GONE);
        }

        // Logic
        btnClose.setOnClickListener(v -> finish());
        
        // Auto-close after 5 seconds like a story (optional, user didn't ask but "view note key" implies ephemeral)
        // For now, keep it static until user asks for story behavior.
        progressBar.setProgress(100); 
    }

    private String getTimeAgo(long diffMillis) {
        long seconds = diffMillis / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;

        if (days > 0) return getString(R.string.time_days_ago, days);
        if (hours > 0) return getString(R.string.time_hours_ago, hours);
        if (minutes > 0) return getString(R.string.time_minutes_ago, minutes);
        return getString(R.string.time_just_now);
    }
}
