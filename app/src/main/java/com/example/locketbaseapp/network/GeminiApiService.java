package com.example.locketbaseapp.network;



import com.example.locketbaseapp.model.GeminiRequest;
import com.example.locketbaseapp.model.GeminiResponse;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;
import retrofit2.http.Query;
public interface GeminiApiService {
    // Model choice
    @POST("v1beta/models/gemini-2.5-flash-lite:generateContent")
    public Call<GeminiResponse> generateCaptions(
            @Query("key") String apiKey,
            @Body GeminiRequest requestBody
    );
}
