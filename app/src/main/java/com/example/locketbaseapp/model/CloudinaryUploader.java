package com.example.locketbaseapp.model;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class CloudinaryUploader {

    private final String cloudName;
    private final String unsignedPreset;
    private final OkHttpClient client;

    public CloudinaryUploader(String cloudName, String unsignedPreset) {
        this.cloudName = cloudName;
        this.unsignedPreset = unsignedPreset;
        this.client = new OkHttpClient();
    }

    // convert Uri -> File (required by OkHttp)
    private File uriToFile(Context context, Uri uri) throws IOException {
        InputStream inputStream = context.getContentResolver().openInputStream(uri);
        File file = File.createTempFile("avatar", ".jpg", context.getCacheDir());
        FileOutputStream out = new FileOutputStream(file);
        byte[] buf = new byte[1024];
        int len;
        while ((len = inputStream.read(buf)) > 0) {
            out.write(buf, 0, len);
        }
        out.close();
        inputStream.close();
        return file;
    }

    // upload avatar, returns Task<String> with secure_url
    public Task<String> uploadAvatar(Context context, Uri uri) {
        TaskCompletionSource<String> tcs = new TaskCompletionSource<>();
        new Thread(() -> {
            try {
                File file = uriToFile(context, uri);
                String url = "https://api.cloudinary.com/v1_1/" + cloudName + "/image/upload";

                RequestBody fileBody = RequestBody.create(file, MediaType.parse("image/jpeg"));
                MultipartBody requestBody = new MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("file", file.getName(), fileBody)
                        .addFormDataPart("upload_preset", unsignedPreset)
                        .build();

                Request request = new Request.Builder()
                        .url(url)
                        .post(requestBody)
                        .build();

                try (Response resp = client.newCall(request).execute()) {
                    if (!resp.isSuccessful())
                        throw new IOException("Upload failed: " + resp.code() + " " + resp.body().string());

                    String body = resp.body().string();
                    String secureUrl = new JSONObject(body).getString("secure_url");
                    tcs.setResult(secureUrl);
                }

            } catch (Exception e) {
                Log.e("CloudinaryUploader", "Upload error", e);
                tcs.setException(e);
            }
        }).start();
        return tcs.getTask();
    }
}
