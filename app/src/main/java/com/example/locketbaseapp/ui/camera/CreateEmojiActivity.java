package com.example.locketbaseapp.ui.camera;



import android.graphics.Bitmap;

import android.graphics.BitmapFactory;

import android.net.Uri;

import android.os.Bundle;

import android.view.View;

import android.widget.Button;

import android.widget.GridLayout;

import android.widget.ImageView;

import android.widget.ProgressBar;

import android.widget.TextView;

import android.widget.Toast;



import androidx.appcompat.app.AppCompatActivity;



import com.example.locketbaseapp.R;

import com.example.locketbaseapp.service.StickerService;

import com.example.locketbaseapp.utils.EmojiManager;

import com.google.firebase.auth.FirebaseAuth;

import com.google.firebase.auth.FirebaseUser;



import java.io.InputStream;



public class CreateEmojiActivity extends AppCompatActivity {



    private ImageView imgSource, imgResult;

    private Button btnAnalyze, btnAllEmoji;

    private GridLayout gridEmotions;

    private ProgressBar loadingBar;

    private TextView tvStatus;



    private EmojiManager emojiManager;

    private Bitmap sourceBitmap;

    private long currentSessionSeed = -1;



    // Danh sách 9 cảm xúc

    private final String[] EMOTION_LIST = {

            "happy", "laughing", "love",

            "sad", "crying", "angry",

            "shocked", "thinking", "cool"

    };



    @Override

    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_create_emoji);



        // 1. Ánh xạ View

        imgSource = findViewById(R.id.imgSource);

        imgResult = findViewById(R.id.imgResult);

        btnAnalyze = findViewById(R.id.btnAnalyze);

        btnAllEmoji = findViewById(R.id.btnGenerateAll); // Nút ALL nằm ngoài grid

        gridEmotions = findViewById(R.id.gridEmotions);

        loadingBar = findViewById(R.id.loadingBar);

        tvStatus = findViewById(R.id.tvStatus);



        emojiManager = new EmojiManager(this);

        currentSessionSeed = System.currentTimeMillis();



        // 2. Nhận ảnh từ Intent

        String uriString = getIntent().getStringExtra("image_uri");

        if (uriString != null) {

            try {

                InputStream is = getContentResolver().openInputStream(Uri.parse(uriString));

                sourceBitmap = BitmapFactory.decodeStream(is);

                imgSource.setImageBitmap(sourceBitmap);

            } catch (Exception e) {

                Toast.makeText(this, "Lỗi tải ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();

                finish();

            }

        }



        // 3. Sự kiện Phân tích

        btnAnalyze.setOnClickListener(v -> {

            if (sourceBitmap == null) return;

            setLoading(true, "Đang phân tích khuôn mặt...");



            emojiManager.analyzeImage(sourceBitmap, new EmojiManager.EmojiCallback() {

                @Override

                public void onAnalysisSuccess() {

                    setLoading(false, "Xong! Chọn biểu cảm:");

                    gridEmotions.setVisibility(View.VISIBLE);

                    btnAllEmoji.setVisibility(View.VISIBLE);

                }

                @Override

                public void onEmojiGenerated(Bitmap sticker) {}

                @Override

                public void onError(String error) {

                    setLoading(false, "Lỗi: " + error);

                }

            });

        });



        // 4. Sự kiện nút "TẠO HẾT"

        btnAllEmoji.setOnClickListener(v -> startBatchGeneration());



        // 5. Sự kiện các nút Emoji lẻ

        for (int i = 0; i < gridEmotions.getChildCount(); i++) {

            View child = gridEmotions.getChildAt(i);

            if (child instanceof Button) {

                child.setOnClickListener(v -> {

                    String emotionTag = (String) v.getTag();

                    generateSingleSticker(emotionTag);

                });

            }

        }

    }



    // --- LOGIC 1: TẠO LẺ VÀ UPLOAD ---

    private void generateSingleSticker(String emotion) {

        setLoading(true, "Đang vẽ " + emotion + "...");



        emojiManager.generateEmoji(emotion, currentSessionSeed, new EmojiManager.EmojiCallback() {

            @Override public void onAnalysisSuccess() {}



            @Override

            public void onEmojiGenerated(Bitmap sticker) {

                // Vẽ xong -> Hiện ảnh -> Upload ngay

                imgResult.setImageBitmap(sticker);

                tvStatus.setText("Đang lưu lên mây...");

                uploadStickerToCloud(sticker, false); // false = không phải batch

            }



            @Override

            public void onError(String error) {

                setLoading(false, "Lỗi vẽ: " + error);

            }

        });

    }



    // --- LOGIC 2: TẠO BATCH (ĐỆ QUY) ---

    private void startBatchGeneration() {

        // Khóa giao diện

        gridEmotions.setEnabled(false);

        btnAllEmoji.setEnabled(false);

        btnAnalyze.setEnabled(false);



        generateNextInQueue(0);

    }



    private void generateNextInQueue(int index) {

        // Điều kiện dừng

        if (index >= EMOTION_LIST.length) {

            setLoading(false, "Hoàn tất! Đã lưu trọn bộ lên Cloud.");

            Toast.makeText(this, "Xong! Bạn có thể dùng Sticker ngay.", Toast.LENGTH_LONG).show();



            // Mở khóa UI

            gridEmotions.setEnabled(true);

            btnAllEmoji.setEnabled(true);

            btnAnalyze.setEnabled(true);

            return;

        }



        String currentEmotion = EMOTION_LIST[index];

        setLoading(true, "Đang tạo " + currentEmotion + " (" + (index + 1) + "/9)...");



        emojiManager.generateEmoji(currentEmotion, currentSessionSeed, new EmojiManager.EmojiCallback() {

            @Override public void onAnalysisSuccess() {}



            @Override

            public void onEmojiGenerated(Bitmap sticker) {

                imgResult.setImageBitmap(sticker); // Show tiến độ



                // Vẽ xong -> Upload -> Khi Upload xong mới gọi cái tiếp theo (index + 1)

                uploadStickerToCloud(sticker, true, index);

            }



            @Override

            public void onError(String error) {

                android.util.Log.e("BatchGen", "Lỗi " + currentEmotion + ": " + error);

                // Lỗi vẫn chạy tiếp cái sau

                generateNextInQueue(index + 1);

            }

        });

    }



    // --- LOGIC 3: UPLOAD LÊN SUPABASE ---

    // Overload 1: Dùng cho tạo lẻ

    private void uploadStickerToCloud(Bitmap bitmap, boolean isBatch) {

        uploadStickerToCloud(bitmap, isBatch, -1);

    }



    // Overload 2: Dùng chung (có index để đệ quy)

    private void uploadStickerToCloud(Bitmap bitmap, boolean isBatch, int nextIndex) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {

            setLoading(false, "Lỗi: Chưa đăng nhập!");

            return;

        }



        StickerService.uploadSticker(this, bitmap, user.getUid(), new StickerService.UploadCallback() {

            @Override

            public void onUploadSuccess(String url) {

                if (isBatch) {

                    // Nếu là Batch -> Tiếp tục cái sau

                    generateNextInQueue(nextIndex + 1);

                } else {

                    // Nếu là Lẻ -> Kết thúc

                    setLoading(false, "Xong!");

                    Toast.makeText(CreateEmojiActivity.this, "Đã lưu Sticker!", Toast.LENGTH_SHORT).show();

                }

            }



            @Override

            public void onUploadError(String error) {

                if (isBatch) {

                    android.util.Log.e("Upload", "Lỗi upload: " + error);

                    generateNextInQueue(nextIndex + 1); // Vẫn chạy tiếp

                } else {

                    setLoading(false, "Lỗi lưu: " + error);

                }

            }

        });

    }



    private void setLoading(boolean isLoading, String status) {

        loadingBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);

        tvStatus.setText(status);

        btnAnalyze.setEnabled(!isLoading);



        // Khóa/Mở các nút con

        if (gridEmotions.getVisibility() == View.VISIBLE) btnAllEmoji.setEnabled(!isLoading);

        for (int i = 0; i < gridEmotions.getChildCount(); i++) {

            gridEmotions.getChildAt(i).setEnabled(!isLoading);

        }

    }

}