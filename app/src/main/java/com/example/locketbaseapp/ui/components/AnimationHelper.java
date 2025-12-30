package com.example.locketbaseapp.ui.components;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;

import java.util.Random;

public class AnimationHelper {

    private static final Random random = new Random();

    public static ImageView createFloatingImage(Context context, String imageUrl, ViewGroup parent) {
        ImageView imageView = new ImageView(context);
        int size = 150 + random.nextInt(150); // Random size 150-300px
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
        
        // Random horizontal position
        int parentWidth = parent.getWidth() > 0 ? parent.getWidth() : 1080;
        params.leftMargin = random.nextInt(parentWidth - size);
        
        // Start below screen
        params.topMargin = parent.getHeight() > 0 ? parent.getHeight() : 2000;
        
        imageView.setLayoutParams(params);
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        
        // Circular shape (optional, matches Locket style)
        // Note: Requires ShapeableImageView or similar if we want true circle, 
        // but for now standard ImageView with Glide circleCrop is easier.
        
        if (imageUrl != null) {
            Glide.with(context)
                .load(imageUrl)
                .circleCrop()
                .into(imageView);
        } else {
            imageView.setImageResource(R.mipmap.ic_launcher);
        }

        return imageView;
    }

    public static void animateBackgroundScroll(View view, int duration) {
        // Ensure the view is large enough to scroll
        // We scale it up (e.g. height * 2) so we can scroll it
        view.setScaleX(1.2f);
        view.setScaleY(1.5f); // Make it tall
        
        ObjectAnimator translationY = ObjectAnimator.ofFloat(view, "translationY", 0f, -view.getHeight() * 0.4f); 
        translationY.setDuration(duration);
        translationY.setInterpolator(new LinearInterpolator());
        translationY.setRepeatCount(ObjectAnimator.INFINITE);
        translationY.setRepeatMode(ObjectAnimator.REVERSE);
        translationY.start();
        
        // Color hue shift simulation (Alpha pulsing)
        ObjectAnimator alpha = ObjectAnimator.ofFloat(view, "alpha", 0.5f, 0.8f, 0.5f);
        alpha.setDuration(5000);
        alpha.setRepeatCount(ObjectAnimator.INFINITE);
        alpha.start();
    }

    public static void animateFloating(View view, int parentHeight, Runnable onEnd) {
        // Build animation: TranslateY from Bottom (parentHeight) to Top (well above screen)
        float startY = parentHeight;
        float endY = -1500f; // Force go way up

        ObjectAnimator animator = ObjectAnimator.ofFloat(view, "translationY", startY, endY);
        
        // Helper duration (Faster now: 2.5s - 4s)
        long duration = 2500 + random.nextInt(1500); 
        animator.setDuration(duration);
        animator.setInterpolator(new LinearInterpolator()); // Consistent speed

        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (onEnd != null) onEnd.run();
                if (view.getParent() != null) {
                    ((ViewGroup) view.getParent()).removeView(view);
                }
            }
        });

        animator.start();
    }

    public static void animateShake(View view) {
        ObjectAnimator rotate = ObjectAnimator.ofFloat(view, "rotation", 0f, 5f, -5f, 5f, -5f, 0f);
        rotate.setDuration(500);
        rotate.setInterpolator(new AccelerateDecelerateInterpolator());
        rotate.start();
        
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(view, "scaleX", 1f, 1.2f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(view, "scaleY", 1f, 1.2f, 1f);
        scaleX.setDuration(500);
        scaleY.setDuration(500);
        scaleX.start();
        scaleY.start();
    }
}
