package com.example.locketbaseapp.ui.calendar;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.ui.camera.CameraActivity;
import com.example.locketbaseapp.ui.feed.PostFeedController;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.DayModel;


public class DayViewBinder {

    public static void bind(View view, DayModel day) {
        ImageView imgDay = view.findViewById(R.id.imgDay);
        View dotPlaceholder = view.findViewById(R.id.dotPlaceholder);
        View futureSquare = view.findViewById(R.id.futureSquare);
        FrameLayout todayContainer = view.findViewById(R.id.todayContainer);

        // Ẩn tất cả trước
        if (imgDay != null) imgDay.setVisibility(View.GONE);
        if (dotPlaceholder != null) dotPlaceholder.setVisibility(View.GONE);
        if (futureSquare != null) futureSquare.setVisibility(View.GONE);
        if (todayContainer != null) todayContainer.setVisibility(View.GONE);

        if (day.isEmpty()) {
            view.setVisibility(View.INVISIBLE);
            return;
        }

        view.setVisibility(View.VISIBLE);

        if (day.hasImage && day.imageUrl != null) {
            // Có ảnh: hiện ảnh
            imgDay.setVisibility(View.VISIBLE);
            
            Glide.with(view)
                    .load(day.imageUrl)
                    .centerCrop()
                    .into(imgDay);
            
            // Add click listener to navigate to post
            if (day.postId != null) {
                imgDay.setOnClickListener(v -> {
                    Context context = v.getContext();
                    Intent intent = new Intent(context, PostFeedController.class);
                    intent.putExtra("target_post_id", day.postId);
                    context.startActivity(intent);
                });
            }
        } else if (day.isToday()) {
            // Ngày hiện tại: ô vuông vàng với dấu cộng
            if (todayContainer != null) {
                todayContainer.setVisibility(View.VISIBLE);
                todayContainer.setOnClickListener(v -> {
                    Context context = v.getContext();
                    Intent intent = new Intent(context, CameraActivity.class);
                    context.startActivity(intent);
                });
            }
        } else if (day.isFuture()) {
            // Ngày tương lai: ô vuông xám
            if (futureSquare != null) {
                futureSquare.setVisibility(View.VISIBLE);
            }
        } else {
            // Ngày đã qua không có ảnh: chấm tròn
            if (dotPlaceholder != null) {
                dotPlaceholder.setVisibility(View.VISIBLE);
            }
        }
    }

}

