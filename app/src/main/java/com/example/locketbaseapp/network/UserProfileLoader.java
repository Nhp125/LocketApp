package com.example.locketbaseapp.network;

import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;

public class UserProfileLoader {

    public static void load(
            String userId,
            ImageView avatarView,
            TextView nameView
    ) {

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) return;

                    String name = doc.getString("displayName");
                    String avatarUrl = doc.getString("photoUrl");

                    if (name != null) {
                        nameView.setText(name);
                    }
                    if (avatarUrl != null && !avatarUrl.isEmpty()) {
                        Glide.with(avatarView.getContext())
                                .load(avatarUrl)
                                .circleCrop()
                                .into(avatarView);
                    }
                });
    }
}

