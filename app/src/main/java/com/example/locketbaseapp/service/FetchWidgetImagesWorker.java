package com.example.locketbaseapp.service;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Post;
import com.example.locketbaseapp.widget.ImageWidgetProvider;
import com.example.locketbaseapp.widget.WidgetData;
import com.example.locketbaseapp.widget.WidgetStorage;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FetchWidgetImagesWorker extends Worker {

    public FetchWidgetImagesWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            return Result.success();
        }

        String myUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Context context = getApplicationContext();

        try {
            // 1. QUERY POSTS: Lấy 20 bài mới nhất (Giữ nguyên logic query cũ)
            // Lưu ý: Cần đảm bảo bạn đã tạo Index trong Firestore nếu log báo lỗi "requires an index"
            QuerySnapshot postSnap = Tasks.await(db.collection("posts")
                    .whereArrayContains("visibleTo", myUserId) // Logic lọc bạn bè cũ
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(20)
                    .get());

            List<Post> posts = new ArrayList<>();
            for (DocumentSnapshot doc : postSnap.getDocuments()) {
                Post p = doc.toObject(Post.class);
                if (p != null) {
                    p.postId = doc.getId();
                    posts.add(p);
                }
            }

            if (posts.isEmpty()) {
                // Nếu không có bài nào, xóa cache cũ để Widget hiện trạng thái rỗng
                WidgetStorage.clear(context);
                notifyWidgetUpdate(context);
                return Result.success();
            }

            // --- PHẦN QUAN TRỌNG: MANUAL JOIN (GHÉP DỮ LIỆU THỦ CÔNG) ---

            // 2. Lấy danh sách ID những người đăng bài (loại bỏ trùng lặp)
            Set<String> userIds = new HashSet<>();
            for (Post p : posts) {
                if (p.userId != null) userIds.add(p.userId);
            }

            // 3. Query bảng "users" để lấy Avatar (photoUrl) cho từng ID
            Map<String, String> userAvatarMap = new HashMap<>();
            for (String uid : userIds) {
                try {
                    DocumentSnapshot userDoc = Tasks.await(db.collection("users").document(uid).get());
                    // Đọc đúng key "photoUrl" mà ProfileActivity đã lưu
                    String url = userDoc.getString("photoUrl");
                    userAvatarMap.put(uid, url);
                } catch (Exception e) {
                    Log.e("WidgetWorker", "Lỗi lấy user: " + uid);
                }
            }

            // 4. Tải ảnh và Lưu Cache Local
            List<WidgetData> widgetDataList = new ArrayList<>();
            File cacheDir = new File(context.getFilesDir(), "widget_images");
            if (!cacheDir.exists()) cacheDir.mkdirs();

            for (Post p : posts) {
                // Tải ảnh bài viết (Post Image)
                String postLocalPath = downloadAndSaveImage(context, p.imageUrl, cacheDir, "post_" + p.postId + ".jpg", false);

                // Tải Avatar (Lấy URL từ Map đã tạo ở bước 3)
                String avatarUrl = userAvatarMap.get(p.userId);
                String avatarLocalPath = downloadAndSaveImage(context, avatarUrl, cacheDir, "avatar_" + p.userId + ".png", true);

                // Chỉ thêm vào danh sách hiển thị nếu tải được ảnh bài đăng thành công
                if (postLocalPath != null) {
                    widgetDataList.add(new WidgetData(p.postId, postLocalPath, avatarLocalPath,
                            p.timestamp != null ? p.timestamp.toDate().getTime() : 0));
                }
            }

            // 5. Lưu xuống Storage và Cập nhật Widget
            WidgetStorage.saveData(context, widgetDataList);
            notifyWidgetUpdate(context);

            return Result.success();

        } catch (Exception e) {
            e.printStackTrace();
            return Result.retry();
        }
    }

    // Hàm tải ảnh: Hỗ trợ cả Supabase (Post) và Cloudinary (Avatar)
    private String downloadAndSaveImage(Context context, String url, File dir, String fileName, boolean isAvatar) {
        if (url == null || url.isEmpty()) return null;
        File file = new File(dir, fileName);

        // Nếu file đã tồn tại > 0 bytes thì bỏ qua (Cache hit)
        if (file.exists() && file.length() > 0) return file.getAbsolutePath();

        try {
            Bitmap bitmap;
            if (isAvatar) {
                // Avatar: Resize nhỏ (100x100) và Cắt tròn (CircleCrop)
                bitmap = Glide.with(context)
                        .asBitmap()
                        .load(url)
                        .transform(new CircleCrop())
                        .submit(120, 120)
                        .get();
            } else {
                // Post: Resize vừa phải (600x600) để widget đỡ tốn RAM
                bitmap = Glide.with(context)
                        .asBitmap()
                        .load(url)
                        .submit(600, 600)
                        .get();
            }

            FileOutputStream fos = new FileOutputStream(file);
            // Avatar lưu PNG để giữ nền trong suốt, Post lưu JPG cho nhẹ
            bitmap.compress(isAvatar ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 90, fos);
            fos.close();
            return file.getAbsolutePath();
        } catch (Exception e) {
            Log.e("WidgetWorker", "Lỗi tải ảnh: " + url, e);
            return null;
        }
    }

    private void notifyWidgetUpdate(Context context) {
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(context);
        ComponentName thisWidget = new ComponentName(context, ImageWidgetProvider.class);
        int[] appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget);
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.viewFlipper);
    }
}