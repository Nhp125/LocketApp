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

        if (day.isEmpty()) {
            view.setVisibility(View.INVISIBLE);
            return;
        }

        view.setVisibility(View.VISIBLE);

        if (day.hasImage && day.imageUrl != null) {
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
        } else {
            imgDay.setVisibility(View.GONE);
            imgDay.setOnClickListener(null);
        }
    }

}
