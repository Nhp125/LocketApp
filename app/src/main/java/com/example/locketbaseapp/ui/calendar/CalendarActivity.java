package com.example.locketbaseapp.ui.calendar;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.ui.profile.ProfileActivity;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.ui.rewind.RewindActivity;
import com.example.locketbaseapp.model.MonthModel;
import com.example.locketbaseapp.network.FirebaseImageLoader;
import com.example.locketbaseapp.network.UserProfileLoader;
import com.example.locketbaseapp.utils.CalendarDataProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

public class CalendarActivity extends AppCompatActivity {

    private ImageView imgAvatar, btnSetting, btnNext;
    private TextView tvName, btnRewind;
    private RecyclerView rvCalendar;

    private MonthAdapter monthAdapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);

        initView();
        setupTopBar();
        setupCalendar();
    }

    private void initView() {
        imgAvatar = findViewById(R.id.imgAvatar);
        btnSetting = findViewById(R.id.btnSetting);
        btnNext = findViewById(R.id.btnNext);
        tvName = findViewById(R.id.tvName);
        rvCalendar = findViewById(R.id.rvCalendar);
        btnRewind = findViewById(R.id.btnRewind);
    }

    private void setupTopBar() {
        // Tên user (demo)
        tvName.setText("Nguyễn");

        // Click setting
        btnSetting.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProfileActivity.class);
            startActivity(intent);
        });

        // Click Rewind
        btnRewind.setOnClickListener(v -> {
            startActivity(new Intent(this, RewindActivity.class));
        });

        // Click >
        btnNext.setOnClickListener(v -> {
            finish();
        });


        // Avatar click (nếu cần)
        imgAvatar.setOnClickListener(v -> {
            Toast.makeText(this, "Profile", Toast.LENGTH_SHORT).show();
        });
    }

    private void setupCalendar() {
        rvCalendar.setLayoutManager(new LinearLayoutManager(this));

        List<MonthModel> months =
                CalendarDataProvider.generateMonths(2025, 10, 6);

        monthAdapter = new MonthAdapter(months);
        rvCalendar.setAdapter(monthAdapter);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        String currentUserId = user.getUid();

        FirebaseImageLoader.attachImages(
                months,
                currentUserId,
                () -> runOnUiThread(() -> monthAdapter.notifyDataSetChanged())
        );
        UserProfileLoader.load(currentUserId, imgAvatar, tvName);

    }

}

