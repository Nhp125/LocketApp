package com.example.locketbaseapp.utils;

import com.example.locketbaseapp.R;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.locketbaseapp.model.AvatarFeatures;
import com.example.locketbaseapp.model.GeminiRequest;
import com.example.locketbaseapp.model.GeminiResponse;
import com.example.locketbaseapp.network.RetrofitClient;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions;

import java.util.ArrayList;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;


import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EmojiManager {
    private Context context;

    private AvatarFeatures avatarFeatures;



    public interface EmojiCallback {
        void onAnalysisSuccess();
        void onEmojiGenerated(Bitmap sticker);
        void onError(String error);
    }

    public EmojiManager(Context context) {
        this.context = context;
    }

    // --- PROMPTS ---
    private static final String PROMPT_ANALYZE =
            "Analyze the provided image to generate a 3D Avatar description JSON.\n" +
                    "CRITICAL ANTI-BIAS INSTRUCTION: You must accurately identify the subject's ethnicity, skin tone, hair texture, and facial features (nose, lips). Do not default to generic western features.\n" +
                    "STRICT OUTPUT FORMAT: Return ONLY valid JSON. No Markdown.\n" +
                    "REQUIRED JSON SCHEMA:\n" +
                    "{\n" +
                    "  \"gender\": \"male/female\",\n" +
                    "  \"ethnicity\": \"Specific ethnicity (e.g. Vietnamese, African, Caucasian)\",\n" +
                    "  \"age_group\": \"child/teen/adult\",\n" +
                    "  \"skin_tone_desc\": \"Detailed color name AND Hex code (e.g. Pale Ivory #FFE0BD)\",\n" +
                    "  \"face_shape\": \"round/oval/square\",\n" +
                    "  \"nose_shape\": \"Detailed shape (e.g. flat bridge button nose, high bridge)\",\n" +
                    "  \"lip_shape\": \"Detailed shape (e.g. full thick lips, thin lips)\",\n" +
                    "  \"eye_shape\": \"almond/round/monolid\",\n" +
                    "  \"eye_color\": \"color name\",\n" +
                    "  \"hair_texture\": \"Texture (e.g. straight, wavy, curly coils)\",\n" +
                    "  \"hair_length\": \"buzz cut/short/long\",\n" +
                    "  \"hair_volume\": \"flat/thick/voluminous\",\n" +
                    "  \"hair_style\": \"Short description\",\n" +
                    "  \"hair_color\": \"color name\",\n" +
                    "  \"distinctive_features\": \"freckles/beard/mole/none\",\n" +
                    "  \"glasses\": \"description or 'none'\",\n" +
                    "  \"headwear\": \"description or 'none'\",\n" +
                    "  \"accessories\": \"earrings or 'none'\",\n" +
                    "  \"clothing_desc\": \"Color and type of top\"\n" +
                    "}";


    private String getEmotionDescription(String tag) {
        switch (tag.toLowerCase()) {
            case "happy":
                return "Expression: Happy. Soft genuine smile, relaxed eyebrows, sparkling eyes looking directly at camera. Cheerful vibe.";

            case "laughing":
                return "Expression: Rolling on the floor laughing. Eyes squinted shut in '><' shape, mouth wide open laughing, tears of joy streaming from corners of eyes. Head tilted back slightly.";

            case "love":
                return "Expression: Deeply in love. Eyes replaced by large glowing red heart shapes. Rosy red blushing cheeks. Big happy smile. Floating small hearts around head.";

            case "sad":
                return "Expression: Sad and disappointed. Eyebrows slanted upwards with worry. Corners of mouth turned down. Eyes watery and looking down. Melancholic atmosphere.";

            case "crying":
                return "Expression: Loudly crying. Thick streams of tears running down cheeks. Face red and scrunching up. Mouth open in a wail. Eyebrows furrowed in distress.";

            case "angry":
                return "Expression: Furious rage. Eyebrows furrowed deeply in a 'V' shape. Eyes burning with intensity. Face flushed red. Steam coming out of nose or ears. Mouth gritted or shouting.";

            case "shocked":
                return "Expression: Total shock. Eyes wide open with tiny pupils. Jaw dropped open in disbelief. Eyebrows raised high. Hands might be touching cheeks (optional).";

            case "thinking":
                return "Expression: Deeply thinking. One hand resting on chin with finger tapping cheek. Eyes looking upwards to the side. One eyebrow raised inquisitively.";

            case "cool":
                return "Expression: Cool and confident. Wearing dark black sunglasses covering eyes. Slight smirk or confident smile. Chin raised slightly. Relaxed posture.";

            default:
                return "Expression: Neutral pleasant smile. Looking straight ahead. Calm and composed.";
        }
    }

    // --- BƯỚC 1: PHÂN TÍCH (GEMINI) ---
    public void analyzeImage(Bitmap bitmap, EmojiCallback callback) {
        GeminiRequest request = new GeminiRequest();
        request.contents = new ArrayList<>();
        GeminiRequest.Content content = new GeminiRequest.Content();
        content.parts = new ArrayList<>();

        GeminiRequest.Part textPart = new GeminiRequest.Part();
        textPart.text = PROMPT_ANALYZE;
        content.parts.add(textPart);

        GeminiRequest.Part imagePart = new GeminiRequest.Part();
        imagePart.inline_data = new GeminiRequest.InlineData();
        imagePart.inline_data.mime_type = "image/jpeg";
        imagePart.inline_data.data = ImageUtil.convertBitmapToBase64(bitmap);
        content.parts.add(imagePart);
        request.contents.add(content);

        String apiKey = context.getString(R.string.api_key);
        RetrofitClient.getService().generateCaptions(apiKey, request).enqueue(new Callback<GeminiResponse>() {
            @Override
            public void onResponse(Call<GeminiResponse> call, Response<GeminiResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        String rawJson = response.body().candidates.get(0).content.parts.get(0).text;
                        String cleanJson = rawJson.replace("```json", "").replace("```", "").trim();
                        avatarFeatures = new Gson().fromJson(cleanJson, AvatarFeatures.class);
                        callback.onAnalysisSuccess();
                    } catch (Exception e) {
                        callback.onError("Lỗi JSON Gemini: " + e.getMessage());
                    }
                } else {
                    callback.onError("Gemini Error: " + response.code());
                }
            }
            @Override
            public void onFailure(Call<GeminiResponse> call, Throwable t) {
                callback.onError("Lỗi mạng Gemini: " + t.getMessage());
            }
        });
    }

    // --- BƯỚC 2: TẠO PROMPT VẼ ---
    private String buildDrawingPrompt(String emotion) {

        if (avatarFeatures == null) return "";
        String expression = getEmotionDescription(emotion);


        String vol = avatarFeatures.hairVolume;
        if (avatarFeatures.hairLength.toLowerCase().contains("buzz") || avatarFeatures.hairLength.toLowerCase().contains("short")) {
            vol = "flat against head";
        }

        return String.format(
                "A high-quality 3D avatar sticker of a %s %s. " +
                        "Skin: %s, smooth texture. Face: %s, %s, %s eyes. " +
                        "Hair: %s %s style, %s, %s, in %s color. " +
                        "Features: %s. %s " +
                        "Wearing: %s. Accessories: %s, %s, %s. " +
                        "Style: Apple Memoji 3D style, Pixar-style render, clay material, soft lighting, 3D modeling, vibrant colors, white background, die-cut border, 4k resolution.",
                avatarFeatures.ethnicity, avatarFeatures.gender,
                avatarFeatures.skinToneDesc, avatarFeatures.noseShape, avatarFeatures.lipShape, avatarFeatures.eyeShape,
                avatarFeatures.hairTexture, avatarFeatures.hairStyle, avatarFeatures.hairLength, vol, avatarFeatures.hairColor,
                avatarFeatures.distinctiveFeatures, expression,
                avatarFeatures.clothingDesc, avatarFeatures.glasses, avatarFeatures.headwear, avatarFeatures.accessories
        );
    }

    // --- BƯỚC 3: GỌI HUGGING FACE & BƯỚC 4: TÁCH NỀN ---
    public void generateEmoji(String emotionTag, long seed, EmojiCallback callback) {
        if (avatarFeatures == null) {
            callback.onError("Chưa phân tích khuôn mặt!");
            return;
        }

        JsonObject body = new JsonObject();
        body.addProperty("model", "black-forest-labs/flux-schnell"); // Model Schnell
        body.addProperty("prompt", buildDrawingPrompt(emotionTag));
        body.addProperty("image_size", "1024x1024");
        body.addProperty("num_inference_steps", 4);

        if (seed != -1) {
            body.addProperty("seed", seed);
        }

        String rawKey = context.getString(R.string.nebiusai_token).trim();
        String token = "Bearer " + rawKey;

        RetrofitClient.getNebiusAIService().generateImage(token, body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        // NebiusAI trả về URL: {"data": [{"url": "..."}]}
                        String imageUrl = response.body().getAsJsonArray("data")
                                .get(0).getAsJsonObject().get("url").getAsString();

                        // Tải ảnh về
                        downloadImage(imageUrl, callback);
                    } catch (Exception e) {
                        callback.onError(context.getString(R.string.error_parse_json, e.getMessage()));
                    }
                } else {
                    callback.onError(context.getString(R.string.error_silicon_api, response.code()));
                }
            }
            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                callback.onError(context.getString(R.string.error_network_generic, t.getMessage()));
            }
        });
    }

    private void downloadImage(String urlString, EmojiCallback callback) {
        new Thread(() -> {
            try {
                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.connect();
                InputStream is = conn.getInputStream();
                Bitmap bitmap = BitmapFactory.decodeStream(is);

                // Quay về Main Thread để tách nền
                new Handler(Looper.getMainLooper()).post(() -> removeBackground(bitmap, callback));
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onError("Không tải được ảnh: " + e.getMessage()));
            }
        }).start();
    }

    private void removeBackground(Bitmap input, EmojiCallback callback) {
        if (input == null) return;
        Bitmap argb = input.copy(Bitmap.Config.ARGB_8888, true);
        Bitmap scaled = Bitmap.createScaledBitmap(argb, 512, 512, true);

        SubjectSegmenterOptions options = new SubjectSegmenterOptions.Builder().enableForegroundBitmap().build();
        SubjectSegmenter segmenter = SubjectSegmentation.getClient(options);

        segmenter.process(InputImage.fromBitmap(scaled, 0))
                .addOnSuccessListener(result -> {
                    Bitmap sticker = result.getForegroundBitmap();
                    callback.onEmojiGenerated(sticker != null ? sticker : scaled);
                })
                .addOnFailureListener(e -> {
                    Log.e("MLKit", "Lỗi tách nền: " + e.getMessage());
                    callback.onEmojiGenerated(scaled); // Fallback về ảnh gốc
                });
    }
}