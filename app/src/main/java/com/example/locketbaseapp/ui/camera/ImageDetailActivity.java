package com.example.locketbaseapp.ui.camera;

import android.content.Intent;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.github.chrisbanes.photoview.PhotoView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.IOException;
import java.io.InputStream;

public class ImageDetailActivity extends AppCompatActivity {



    private PhotoView photoView;
    private String imageUri;
    public static final String EXTRA_POST_IMAGE_URI = "key_post_image_uri";
    private final androidx.activity.result.ActivityResultLauncher<Intent> editImageLauncher = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
            result -> {
                // Code này chạy khi EditImageActivity đóng lại
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    // Lấy đường dẫn ảnh mới từ Intent trả về
                    Uri editedUri = result.getData().getData();

                    if (editedUri != null) {
                        // Cập nhật biến toàn cục
                        imageUri = editedUri.toString();

                        // Load lại ảnh mới lên màn hình
                        loadImage();

                        // (Tùy chọn) Hiện thông báo
                        Toast.makeText(this, "Đã cập nhật ảnh chỉnh sửa!", Toast.LENGTH_SHORT).show();
                    }
                }
            }
    );
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_detail);

        photoView = findViewById(R.id.photoView);
        Button btnEdit = findViewById(R.id.btnEdit);
        Button btnPost = findViewById(R.id.btnPost);
        FloatingActionButton fabEmoji = findViewById(R.id.fabEmoji);

        imageUri = getIntent().getStringExtra("image_uri");

        if (imageUri != null) {
            loadImage();
        }

        btnEdit.setOnClickListener(v -> openEditActivity());
        btnPost.setOnClickListener(v -> {
                if (imageUri != null) {
                    postImage();
                } else {
                    Toast.makeText(this, "Lỗi: Không tìm thấy ảnh", Toast.LENGTH_SHORT).show();
                }
            });
        fabEmoji.setOnClickListener(v -> {
            if (imageUri != null) {

                // Kiểm tra xem class CreateEmojiActivity có tồn tại không
                try {
                    Intent intent = new Intent(ImageDetailActivity.this, CreateEmojiActivity.class);
                    intent.putExtra("image_uri", imageUri);
                    startActivity(intent);
                    Log.d("DEBUG_FAB", "Đã gọi startActivity");
                } catch (Exception e) {
                    Log.e("DEBUG_FAB", "Lỗi start activity: " + e.getMessage());
                    e.printStackTrace(); // In lỗi ra Logcat
                    Toast.makeText(this, "Lỗi mở màn hình: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            } else {
                Log.e("DEBUG_FAB", "URI bị NULL");
                Toast.makeText(this, "Không tìm thấy ảnh (URI Null)!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadImage() {
        Uri uri = Uri.parse(imageUri);

        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            ExifInterface exif = new ExifInterface(inputStream);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);

            int rotation = 0;
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    rotation = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    rotation = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    rotation = 270;
                    break;
            }

            if (inputStream != null) {
                inputStream.close();
            }

            Glide.with(this)
                    .load(uri)
                    .into(photoView);

            if (rotation != 0) {
                photoView.setRotation(rotation);
            }

        } catch (IOException e) {
            e.printStackTrace();
            Glide.with(this)
                    .load(uri)
                    .into(photoView);
        }
    }

    private void openEditActivity() {
        Intent intent = new Intent(this, EditImageActivity.class);
        intent.putExtra("image_uri", imageUri);
        editImageLauncher.launch(intent);
    }

    private void postImage() {
        Intent intent = new Intent(ImageDetailActivity.this, CameraActivity.class);

        intent.putExtra(EXTRA_POST_IMAGE_URI, imageUri);

        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        intent.setData(Uri.parse(imageUri));

        startActivity(intent);

        finish();
    }
}
