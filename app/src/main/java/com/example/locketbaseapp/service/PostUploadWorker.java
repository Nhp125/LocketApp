package com.example.locketbaseapp.service;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.database.AppDatabase;
import com.example.locketbaseapp.model.PendingPost;
import com.example.locketbaseapp.notification.NotificationHelper;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class PostUploadWorker extends Worker {

    private final AppDatabase db;
    private final Gson gson;

    public PostUploadWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
        db = AppDatabase.getDatabase(context);
        gson = new Gson();
    }

    @NonNull
    @Override
    public Result doWork() {
        Log.d("UploadWorker", "Starting upload job...");
        
        // 1. Get Pending Posts
        List<PendingPost> posts = db.pendingPostDao().getAllPendingPosts();
        if (posts.isEmpty()) {
            return Result.success();
        }

        String SUPABASE_URL = getApplicationContext().getString(R.string.SUPABASE_URL);
        String SUPABASE_KEY = getApplicationContext().getString(R.string.SUPABASE_KEY);
        String BUCKET_NAME = getApplicationContext().getString(R.string.BUCKET_NAME);

        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) return Result.failure();

        String currentUserId = auth.getCurrentUser().getUid();

        for (PendingPost post : posts) {
            File fileToUpload = new File(post.filePath);
            if (!fileToUpload.exists()) {
                // File deleted locally? Impossible to upload. Remove from DB.
                db.pendingPostDao().delete(post);
                continue;
            }

            try {
                // 2. Upload to Supabase (Synchronous)
                String publicUrl = uploadToSupabase(fileToUpload, SUPABASE_URL, SUPABASE_KEY, BUCKET_NAME);
                if (publicUrl == null) {
                    // Upload failed (Network or Server). Retry later.
                    return Result.retry(); 
                }

                // 3. Upload to Firestore (Synchronous Block)
                String firestoreId = uploadToFirestore(post, currentUserId, publicUrl);
                if (firestoreId != null) {
                    // Success!
                    // Trigger Push Notification via Helper
                    NotificationHelper.notifyNewPost(
                            getApplicationContext(),
                            firestoreId,
                            publicUrl,
                            post.caption
                    );

                    // 4. Delete from Queue
                    db.pendingPostDao().delete(post);
                } else {
                    return Result.retry();
                }

            } catch (Exception e) {
                e.printStackTrace();
                return Result.retry();
            }
        }

        return Result.success();
    }

    private String uploadToSupabase(File file, String url, String key, String bucket) throws Exception {
        OkHttpClient client = new OkHttpClient();
        RequestBody body = RequestBody.create(file, MediaType.parse("image/jpeg"));
        String fileName = "post_" + System.currentTimeMillis() + ".jpg";
        String uploadUrl = url + "/storage/v1/object/" + bucket + "/" + fileName;

        Request request = new Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", "Bearer " + key)
                .addHeader("apikey", key)
                .addHeader("x-upsert", "true")
                .put(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful()) {
                 return url + "/storage/v1/object/public/" + bucket + "/" + fileName;
            } else {
                Log.e("UploadWorker", "Supabase Error: " + response.code());
                return null;
            }
        }
    }

    private String uploadToFirestore(PendingPost post, String userId, String imageUrl) {
        // Convert visibleTo JSON -> List
        List<String> visibleTo = gson.fromJson(post.visibleToJson, new TypeToken<List<String>>(){}.getType());
        
        Map<String, Object> postData = new HashMap<>();
        postData.put("userId", userId);
        postData.put("imageUrl", imageUrl);
        postData.put("caption", post.caption);
        postData.put("timestamp", FieldValue.serverTimestamp()); 
        postData.put("visibleTo", visibleTo);
        postData.put("isSecure", post.isSecure);

        try {
            // Blocking call to Firestore and get ID
            com.google.firebase.firestore.DocumentReference docRef = 
                  Tasks.await(FirebaseFirestore.getInstance().collection("posts").add(postData));
            return docRef.getId();
        } catch (ExecutionException | InterruptedException e) {
            e.printStackTrace();
            return null;
        }
    }
}
