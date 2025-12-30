package com.example.locketbaseapp.network;

import com.google.gson.JsonObject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface NebiusAIApiService {

    @POST("v1/images/generations")
    Call<JsonObject> generateImage(
            @Header("Authorization") String token,
            @Body JsonObject body
    );
}