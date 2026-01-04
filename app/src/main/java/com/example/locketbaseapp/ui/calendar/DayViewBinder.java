package com.example.locketbaseapp.ui.calendar;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.ui.feed.PostFeedController;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.DayModel;


public class DayViewBinder {

    public static void bind(View view, DayModel day) {
        ImageView imgDay = view.findViewById(R.id.imgDay);
        View dotPlaceholder = view.findViewById(R.id.dotPlaceholder);

        if (day.isEmpty()) {
            view.setVisibility(View.INVISIBLE);
            return;
        }

        view.setVisibility(View.VISIBLE);

        if (day.hasImage && day.imageUrl != null) {
            // Có ảnh: hiện ảnh, ẩn chấm tròn
            imgDay.setVisibility(View.VISIBLE);
            if (dotPlaceholder != null) {
                dotPlaceholder.setVisibility(View.GONE);
            }
            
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
        } else {
            // Không có ảnh: ẩn ảnh, hiện chấm tròn
            imgDay.setVisibility(View.GONE);
            if (dotPlaceholder != null) {
                dotPlaceholder.setVisibility(View.VISIBLE);
            }
            imgDay.setOnClickListener(null);
        }
    }

}
