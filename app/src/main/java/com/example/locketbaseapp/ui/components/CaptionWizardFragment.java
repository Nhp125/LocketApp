package com.example.locketbaseapp.ui.components;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;


import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.GeminiRequest;
import com.example.locketbaseapp.model.GeminiResponse;
import com.example.locketbaseapp.network.RetrofitClient;
import com.example.locketbaseapp.utils.ImageUtil;

public class CaptionWizardFragment extends BottomSheetDialogFragment {

    private final Bitmap imageBitmap;
    private OnCaptionSelectedListener listener;
    private ProgressBar progressBar;
    private ListView listView;

    // Interface để gửi caption được chọn về lại Activity cha
    public interface OnCaptionSelectedListener {
        void onCaptionSelected(String caption);
    }

    // Constructor nhận ảnh và listener
    public CaptionWizardFragment(Bitmap bitmap, OnCaptionSelectedListener listener) {
        this.imageBitmap = bitmap;
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Inflate layout đúng tên quy ước
        View view = inflater.inflate(R.layout.fragment_caption_wizard, container, false);

        progressBar = view.findViewById(R.id.progressBarLoading);
        listView = view.findViewById(R.id.listViewCaptions);

        // Gọi AI ngay khi Fragment hiện lên
        callGeminiFlashLite();

        return view;
    }

    private void callGeminiFlashLite() {
        // 1. Chuẩn bị Request Body
        GeminiRequest request = new GeminiRequest();
        request.contents = new ArrayList<>();

        GeminiRequest.Content content = new GeminiRequest.Content();
        content.parts = new ArrayList<>();

        // --- Phần Text Prompt ---
        GeminiRequest.Part textPart = new GeminiRequest.Part();
        // Prompt được tối ưu để trả về JSON sạch
        textPart.text = "Analyze this image and generate 5 witty, funny captions (under 12 words) in Vietnamese for Gen Z. " +
                "IMPORTANT: Return ONLY a raw JSON Array of strings. " +
                "Example: [\"Caption 1\", \"Caption 2\"]. " +
                "Do not use Markdown code blocks.";
        content.parts.add(textPart);

        // --- Phần Ảnh (Base64) ---
        GeminiRequest.Part imagePart = new GeminiRequest.Part();
        imagePart.inline_data = new GeminiRequest.InlineData();
        imagePart.inline_data.mime_type = "image/jpeg";
        imagePart.inline_data.data = ImageUtil.convertBitmapToBase64(imageBitmap); // Compress and convert
        content.parts.add(imagePart);

        request.contents.add(content);

        // 2. Gọi API
        String API_KEY = getString(R.string.api_key);

        // Gọi service (Đảm bảo endpoint trong GeminiApiService trỏ tới gemini-2.5-flash-lite)
        RetrofitClient.getService().generateCaptions(API_KEY, request).enqueue(new Callback<GeminiResponse>() {
            @Override
            public void onResponse(Call<GeminiResponse> call, Response<GeminiResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        // Lấy text thô
                        if (response.body().candidates == null || response.body().candidates.isEmpty()) {
                            showError("AI doesn't respond");
                            return;
                        }

                        String rawText = response.body().candidates.get(0).content.parts.get(0).text;

                        // Làm sạch chuỗi JSON (Xóa ```json nếu có)
                        String cleanJson = rawText.replace("```json", "")
                                .replace("```", "")
                                .trim();

                        // Parse JSON Array thành List Java
                        JsonArray jsonArray = JsonParser.parseString(cleanJson).getAsJsonArray();
                        List<String> captions = new ArrayList<>();
                        for (int i = 0; i < jsonArray.size(); i++) {
                            captions.add(jsonArray.get(i).getAsString());
                        }

                        // Hiển thị
                        showResults(captions);

                    } catch (Exception e) {
                        e.printStackTrace();
                        showError("Data reading error: " + e.getMessage());
                    }
                } else {
                    showError("Server error: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<GeminiResponse> call, Throwable t) {
                showError("Connection error: " + t.getMessage());
            }
        });
    }

    private void showResults(List<String> captions) {
        if (getContext() == null) return;

        progressBar.setVisibility(View.GONE);
        listView.setVisibility(View.VISIBLE);

        // Dùng Adapter mặc định cho nhanh gọn
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                getContext(),
                android.R.layout.simple_list_item_1, // Layout mặc định có sẵn của Android
                captions
        );
        listView.setAdapter(adapter);

        // Sự kiện click vào 1 dòng
        listView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedCaption = captions.get(position);
            if (listener != null) {
                listener.onCaptionSelected(selectedCaption);
            }
            dismiss(); // Đóng BottomSheet
        });
    }

    private void showError(String message) {
        if (getContext() == null) return;
        progressBar.setVisibility(View.GONE);
        Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        dismiss(); // Đóng nếu lỗi để người dùng tự nhập
    }
}