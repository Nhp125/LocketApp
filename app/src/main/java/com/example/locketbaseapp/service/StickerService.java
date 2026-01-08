package com.example.locketbaseapp.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Sticker;
import com.example.locketbaseapp.ui.camera.CreateEmojiActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class StickerService {
    private static final String TAG = "StickerService";

    // Cấu hình Supabase Sticker
    private static final String SUPABASE_URL = "https://rsqewzphxlukcbkzrmrn.supabase.co";
    //private String SUPABASE_KEY;SUPABASE_KEY = getString(R.string.SUPABASE_KEY_STICKER);

    private static final String BUCKET_NAME = "stickers";

    private static final OkHttpClient client = new OkHttpClient();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    public interface StickerCallback {
        void onSuccess(List<Sticker> stickers);
        void onError(String error);
    }

    public interface UploadCallback {
        void onUploadSuccess(String url);
        void onUploadError(String error);
    }

    // --- 1. UPLOAD STICKER LÊN STORAGE & LƯU DB ---
    public static void uploadSticker(CreateEmojiActivity context, Bitmap bitmap, String userId, UploadCallback callback) {
        String SUPABASE_KEY = context.getString(R.string.SUPABASE_KEY_STICKER);
        new Thread(() -> {
            try {
                // A. Nén ảnh thành PNG (giữ nền trong suốt)
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos);
                byte[] data = bos.toByteArray();

                // B. Upload lên Storage
                String fileName = userId + "_" + System.currentTimeMillis() + ".png";
                String uploadUrl = SUPABASE_URL + "/storage/v1/object/" + BUCKET_NAME + "/" + fileName;

                RequestBody body = RequestBody.create(data, MediaType.parse("image/png"));
                Request request = new Request.Builder()
                        .url(uploadUrl)
                        .addHeader("Authorization", "Bearer " + SUPABASE_KEY)
                        .addHeader("apikey", SUPABASE_KEY)
                        .addHeader("Content-Type", "image/png")
                        .put(body)
                        .build();

                Response response = client.newCall(request).execute();
                if (!response.isSuccessful()) {
                    mainHandler.post(() -> callback.onUploadError("Upload failed: " + response.code()));
                    return;
                }

                // C. Lấy link ảnh
                String publicUrl = SUPABASE_URL + "/storage/v1/object/public/" + BUCKET_NAME + "/" + fileName;

                // D. Lưu vào Database (Gắn user_id)
                saveStickerRefToDb(SUPABASE_KEY,publicUrl, userId, callback);

            } catch (Exception e) {
                e.printStackTrace();
                mainHandler.post(() -> callback.onUploadError(e.getMessage()));
            }
        }).start();
    }

    private static void saveStickerRefToDb(String SUPABASE_KEY, String url, String userId, UploadCallback callback) throws IOException {
        String endpoint = SUPABASE_URL + "/rest/v1/stickers";
        String jsonBody = String.format("{\"url\": \"%s\", \"user_id\": \"%s\", \"name\": \"AI Emoji\"}", url, userId);

        RequestBody body = RequestBody.create(jsonBody, MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer " + SUPABASE_KEY)
                .addHeader("apikey", SUPABASE_KEY)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        Response response = client.newCall(request).execute();
        if (response.isSuccessful()) {
            mainHandler.post(() -> callback.onUploadSuccess(url));
        } else {
            mainHandler.post(() -> callback.onUploadError("DB Save failed: " + response.code()));
        }
    }

    // --- 2. FETCH STICKERS (LỌC THEO USER_ID) ---
    public static void fetchStickers(Context context, String userId, StickerCallback callback) {
        String SUPABASE_KEY = context.getString(R.string.SUPABASE_KEY_STICKER);
        new Thread(() -> {
            try {
                // Query: Lấy tất cả sticker của user này
                String endpoint = SUPABASE_URL + "/rest/v1/stickers?user_id=eq." + userId + "&select=*";

                Request request = new Request.Builder()
                        .url(endpoint)
                        .addHeader("apikey", SUPABASE_KEY)
                        .addHeader("Authorization", "Bearer " + SUPABASE_KEY)
                        .get()
                        .build();

                Response response = client.newCall(request).execute();

                if (response.isSuccessful() && response.body() != null) {
                    String json = response.body().string();
                    JSONArray array = new JSONArray(json);
                    List<Sticker> stickers = new ArrayList<>();

                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        String id = String.valueOf(obj.optInt("id"));
                        String url = obj.optString("url");
                        // Nếu model Sticker cần name, có thể để mặc định hoặc lấy từ DB
                        stickers.add(new Sticker(id, "Sticker", url));
                    }

                    mainHandler.post(() -> callback.onSuccess(stickers));
                } else {
                    mainHandler.post(() -> callback.onError("HTTP " + response.code()));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }
}