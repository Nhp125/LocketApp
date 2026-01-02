package com.example.locketbaseapp.network;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {
    private static Retrofit retrofit;

    private static Retrofit nebiusRetrofit = null;
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/";
    private static final String NEBIUS_BASE_URL = "https://api.studio.nebius.ai/";
    public static GeminiApiService getService() {
        if (retrofit == null) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(GeminiApiService.class);
    }

    public static NebiusAIApiService getNebiusAIService() {
        if (nebiusRetrofit == null) {
            // Cấu hình Timeout cao (60s) vì vẽ ảnh vẫn tốn thời gian
            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .build();

            nebiusRetrofit = new Retrofit.Builder()
                    .baseUrl(NEBIUS_BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return nebiusRetrofit.create(NebiusAIApiService.class);
    }


}