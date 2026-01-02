package com.example.locketbaseapp.network;

import com.example.locketbaseapp.model.DayModel;
import com.example.locketbaseapp.model.MonthModel;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.Timestamp;

import java.util.Calendar;
import java.util.List;

public class FirebaseImageLoader {

    public static void attachImages(
            List<MonthModel> months,
            String currentUserId,
            Runnable onDone
    ) {

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("posts")
                .whereEqualTo("userId", currentUserId)   // 🔥 LỌC TẠI FIRESTORE
                .get()
                .addOnSuccessListener(query -> {

                    for (QueryDocumentSnapshot doc : query) {

                        Timestamp ts = doc.getTimestamp("timestamp");
                        String imageUrl = doc.getString("imageUrl");

                        if (ts == null || imageUrl == null) continue;

                        Calendar cal = Calendar.getInstance();
                        cal.setTime(ts.toDate());

                        int year = cal.get(Calendar.YEAR);
                        int month = cal.get(Calendar.MONTH);
                        int dayOfMonth = cal.get(Calendar.DAY_OF_MONTH);

                        for (MonthModel m : months) {
                            if (m.year == year && m.month == month) {
                                for (DayModel d : m.days) {
                                    if (!d.isEmpty() && d.day == dayOfMonth) {
                                        d.hasImage = true;
                                        d.imageUrl = imageUrl;
                                        d.postId = doc.getId(); // Store post ID for navigation
                                    }
                                }
                            }
                        }
                    }

                    onDone.run();
                });
    }
}




