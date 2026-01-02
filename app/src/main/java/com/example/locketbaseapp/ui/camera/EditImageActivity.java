package com.example.locketbaseapp.ui.camera;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.SimpleTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.ui.components.AdjustFragment;
import com.example.locketbaseapp.ui.components.ColorPickerAdapter;
import com.example.locketbaseapp.ui.components.FilterAdapter;
import com.example.locketbaseapp.ui.components.StickerBSFragment;
import com.yalantis.ucrop.UCrop;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ja.burhanrashid52.photoeditor.OnPhotoEditorListener;
import ja.burhanrashid52.photoeditor.PhotoEditor;
import ja.burhanrashid52.photoeditor.PhotoEditorView;
import ja.burhanrashid52.photoeditor.SaveSettings;
import ja.burhanrashid52.photoeditor.ViewType;

public class EditImageActivity extends AppCompatActivity implements
        AdjustFragment.OnAdjustListener,
        StickerBSFragment.StickerListener,
        FilterAdapter.OnFilterSelectedListener {

    // Request Codes
    private static final int UCROP_REQUEST_CODE = 69;
    private static final int PERMISSION_REQUEST_CODE = 101;

    // Core Components
    private PhotoEditorView photoEditorView;
    private PhotoEditor mPhotoEditor;
    private String imageUri;
    private Bitmap originalBitmap; // Bitmap gốc sạch (để reset hoặc apply filter)
    private Bitmap currentBitmap;  // Bitmap đang hiển thị (đã qua crop/adjust)

    // UI Layouts
    private FrameLayout controlPanel, adjustContainer;
    private RecyclerView rvColors, rvFilters;
    private View btnUndo;
    private TextView tvTitle; // Tiêu đề thanh công cụ nếu cần

    // Tabs
    private View tabCrop, tabAdjust, tabFilter, tabDoodle, tabSticker;

    // States
    private float mBrightness = 1.0f;
    private float mContrast = 1.0f;
    private FilterType currentFilterType = FilterType.NONE;

    // Filter Type Enum (Đồng bộ với FilterAdapter cũ của bạn)
    public enum FilterType {
        NONE, GRAYSCALE, SEPIA, BRIGHT, VINTAGE
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_image);

        initViews();

        // Khởi tạo PhotoEditor ngay sau khi initViews
        // setClipSourceImage = true để sticker không bị tràn ra ngoài ảnh
        mPhotoEditor = new PhotoEditor.Builder(this, photoEditorView)
                .setPinchTextScalable(true)
                .setClipSourceImage(true)
                .build();

        // Lắng nghe sự kiện để hiện nút Undo
        mPhotoEditor.setOnPhotoEditorListener(new OnPhotoEditorListener() {
            @Override
            public void onTouchSourceImage(@NonNull MotionEvent motionEvent) {

            }

            @Override public void onEditTextChangeListener(View rootView, String text, int colorCode) {}
            @Override public void onAddViewListener(ViewType viewType, int numberOfAddedViews) {
                btnUndo.setVisibility(View.VISIBLE);
            }
            @Override public void onRemoveViewListener(ViewType viewType, int numberOfAddedViews) {
                if (numberOfAddedViews == 0) btnUndo.setVisibility(View.GONE);
            }
            @Override public void onStartViewChangeListener(ViewType viewType) {}
            @Override public void onStopViewChangeListener(ViewType viewType) {}
        });

        // Load ảnh từ Intent
        imageUri = getIntent().getStringExtra("image_uri");
        if (imageUri != null) {
            loadImage(Uri.parse(imageUri));
        }

        setupBottomTabs();
        setupColorPicker();
    }

    private void initViews() {
        photoEditorView = findViewById(R.id.photoEditorView);
        controlPanel = findViewById(R.id.controlPanel);
        adjustContainer = findViewById(R.id.adjustContainer);
        rvColors = findViewById(R.id.rvColors);
        rvFilters = findViewById(R.id.rvFilters);
        btnUndo = findViewById(R.id.btnUndo);

        // Mapping Tabs (Sử dụng helper để set icon/text nhanh)
        tabCrop = findViewById(R.id.tabCrop); setupTabIcon(tabCrop, android.R.drawable.ic_menu_crop, getString(R.string.action_crop)); // Thay icon của bạn vào
        tabAdjust = findViewById(R.id.tabAdjust); setupTabIcon(tabAdjust, android.R.drawable.ic_menu_preferences, getString(R.string.action_adjust));
        tabFilter = findViewById(R.id.tabFilter); setupTabIcon(tabFilter, android.R.drawable.ic_menu_view, getString(R.string.action_filter));
        tabDoodle = findViewById(R.id.tabDoodle); setupTabIcon(tabDoodle, android.R.drawable.ic_menu_edit, getString(R.string.action_doodle));
        tabSticker = findViewById(R.id.tabSticker); setupTabIcon(tabSticker, android.R.drawable.ic_menu_my_calendar, getString(R.string.action_sticker));

        // Top Bar Actions
        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnSave).setOnClickListener(v -> checkPermissionAndSave());
        btnUndo.setOnClickListener(v -> mPhotoEditor.undo());
    }

    private void setupTabIcon(View view, int iconRes, String text) {
        // Lưu ý: ID trong layout item_tool_button.xml phải là @+id/icon và @+id/text
        ImageView icon = view.findViewById(R.id.icon);
        TextView textView = view.findViewById(R.id.text);
        if (icon != null) icon.setImageResource(iconRes);
        if (textView != null) textView.setText(text);
    }

    // --- LOAD ẢNH ---
    private void loadImage(Uri uri) {
        // Dùng Glide tải Bitmap để dễ xử lý (resize, copy)
        Glide.with(this)
                .asBitmap()
                .load(uri)
                .into(new SimpleTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                        // Tạo bản sao có thể chỉnh sửa (Mutable)
                        originalBitmap = resource.copy(Bitmap.Config.ARGB_8888, true);
                        currentBitmap = originalBitmap.copy(Bitmap.Config.ARGB_8888, true);

                        // Set vào PhotoEditor
                        photoEditorView.getSource().setImageBitmap(currentBitmap);

                        // Sau khi có bitmap, mới setup filter (vì cần ảnh preview)
                        setupFilters();
                    }
                });
    }

    // --- SETUP TABS LOGIC ---

    private void setupBottomTabs() {
        // 1. CROP: Dùng uCrop
        tabCrop.setOnClickListener(v -> {
            disableBrush();
            hidePanel();
            if (imageUri != null) startUCrop(Uri.parse(imageUri));
            // Lưu ý: uCrop sẽ lưu file tạm và trả về trong onActivityResult
        });

        // 2. ADJUST: Chỉnh sáng/tương phản
        tabAdjust.setOnClickListener(v -> {
            disableBrush();
            showPanel(adjustContainer);

            // Nếu Fragment chưa add thì add vào
            if (getSupportFragmentManager().findFragmentById(R.id.adjustContainer) == null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.adjustContainer, AdjustFragment.newInstance(mBrightness, mContrast))
                        .commit();
            }
        });

        // 3. FILTER: Bộ lọc màu
        tabFilter.setOnClickListener(v -> {
            disableBrush();
            showPanel(rvFilters);
        });

        // 4. DOODLE: Vẽ
        tabDoodle.setOnClickListener(v -> {
            showPanel(rvColors);
            mPhotoEditor.setBrushDrawingMode(true); // Kích hoạt vẽ
            Toast.makeText(this, "Đã bật bút vẽ", Toast.LENGTH_SHORT).show();
        });

        // 5. STICKER: Mở BottomSheet
        tabSticker.setOnClickListener(v -> {
            disableBrush();
            hidePanel();
            StickerBSFragment bs = new StickerBSFragment();
            bs.setListener(this); // Implement listener của Activity
            bs.show(getSupportFragmentManager(), "StickerBS");
        });
    }

    // --- CROP LOGIC (uCrop) ---
    private void startUCrop(Uri sourceUri) {
        String destFileName = "crop_" + System.currentTimeMillis() + ".jpg";
        UCrop.Options options = new UCrop.Options();
        options.setCompressionQuality(90);
        options.setHideBottomControls(false);
        options.setFreeStyleCropEnabled(false); // Khóa tỉ lệ nếu muốn

        // Màu sắc theo theme
        options.setToolbarColor(ContextCompat.getColor(this, R.color.black));
        options.setStatusBarColor(ContextCompat.getColor(this, R.color.black));
        options.setToolbarWidgetColor(ContextCompat.getColor(this, R.color.white));
        options.setActiveControlsWidgetColor(ContextCompat.getColor(this, R.color.yellow_button));

        UCrop.of(sourceUri, Uri.fromFile(new File(getCacheDir(), destFileName)))
                .withOptions(options)
                .withAspectRatio(1, 1) // Ép vuông (chuẩn Widget) hoặc bỏ dòng này để Free
                .start(this, UCROP_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == UCROP_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            final Uri resultUri = UCrop.getOutput(data);
            if (resultUri != null) {
                // Update ảnh mới sau khi crop
                imageUri = resultUri.toString(); // Cập nhật URI hiện tại
                loadImage(resultUri); // Load lại ảnh vào Editor

                // Clear các layer vẽ cũ (vì vị trí đã lệch) hoặc giữ lại tùy logic
                mPhotoEditor.clearAllViews();
            }
        }
    }

    // --- ADJUST LOGIC (Brightness/Contrast) ---
    @Override
    public void onBrightnessChanged(float value) {
        mBrightness = value;
        applyAdjustments();
    }

    @Override
    public void onContrastChanged(float value) {
        mContrast = value;
        applyAdjustments();
    }

    private void applyAdjustments() {
        if (originalBitmap == null) return;

        // Tính toán ma trận màu
        float bright = (mBrightness - 1.0f) * 50; // Scale lại cho hợp lý
        ColorMatrix cm = new ColorMatrix(new float[] {
                mContrast, 0, 0, 0, bright,
                0, mContrast, 0, 0, bright,
                0, 0, mContrast, 0, bright,
                0, 0, 0, 1, 0
        });

        // Áp dụng lên một bitmap tạm (dựa trên original)
        Bitmap temp = Bitmap.createBitmap(originalBitmap.getWidth(), originalBitmap.getHeight(), originalBitmap.getConfig());
        Canvas canvas = new Canvas(temp);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(cm));
        canvas.drawBitmap(originalBitmap, 0, 0, paint);

        // Cập nhật lại ảnh nền của Editor
        // Lưu ý: Nếu đang có Filter, ta phải apply Filter lên temp này nữa.
        // Để đơn giản, ở đây ta ưu tiên Adjust đè lên ảnh gốc.
        photoEditorView.getSource().setImageBitmap(temp);
        currentBitmap = temp; // Cập nhật current

        // Nếu đang có filter, apply lại filter
        if (currentFilterType != FilterType.NONE) {
            onFilterSelected(currentFilterType);
        }
    }

    // --- FILTER LOGIC ---
    private void setupFilters() {
        if (originalBitmap == null) return;

        // Dùng FilterAdapter cũ của bạn, nhưng chỉnh lại constructor nếu cần
        FilterAdapter adapter = new FilterAdapter(this, originalBitmap, this);
        rvFilters.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvFilters.setAdapter(adapter);
    }

    @Override
    public void onFilterSelected(FilterType filterType) {
        currentFilterType = filterType;

        // Logic apply filter (Copy từ EditImageActivity cũ của bạn)
        // Áp dụng lên currentBitmap (đã qua adjust brightness)

        Bitmap filtered = applyFilterToBitmap(currentBitmap, filterType);
        photoEditorView.getSource().setImageBitmap(filtered);
    }

    // Copy hàm applyFilterToBitmap từ code cũ của bạn vào đây
    private Bitmap applyFilterToBitmap(Bitmap source, FilterType filter) {
        ColorMatrix colorMatrix = new ColorMatrix();

        switch (filter) {
            case GRAYSCALE:
                colorMatrix.setSaturation(0);
                break;
            case SEPIA:
                colorMatrix.setSaturation(0);
                ColorMatrix sepiaMatrix = new ColorMatrix();
                sepiaMatrix.set(new float[] {
                        0.393f, 0.769f, 0.189f, 0, 0,
                        0.349f, 0.686f, 0.168f, 0, 0,
                        0.272f, 0.534f, 0.131f, 0, 0,
                        0, 0, 0, 1, 0
                });
                colorMatrix.postConcat(sepiaMatrix);
                break;
            case BRIGHT:
                colorMatrix.set(new float[] {
                        1.2f, 0, 0, 0, 25,
                        0, 1.2f, 0, 0, 25,
                        0, 0, 1.2f, 0, 25,
                        0, 0, 0, 1, 0
                });
                break;
            case VINTAGE:
                colorMatrix.set(new float[] {
                        0.9f, 0.5f, 0.1f, 0, 0,
                        0.3f, 0.8f, 0.1f, 0, 0,
                        0.2f, 0.3f, 0.5f, 0, 0,
                        0, 0, 0, 1, 0
                });
                break;
            case NONE:
            default:
                return source.copy(source.getConfig(), true);
        }

        Bitmap result = Bitmap.createBitmap(source.getWidth(), source.getHeight(),
                source.getConfig());
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
        canvas.drawBitmap(source, 0, 0, paint);

        return result;
    }

    // --- DOODLE LOGIC ---
    private void setupColorPicker() {
        // List màu cơ bản
        List<Integer> colors = new ArrayList<>(Arrays.asList(
                ContextCompat.getColor(this, R.color.white),
                ContextCompat.getColor(this, R.color.black),
                ContextCompat.getColor(this, R.color.yellow_button), // Vàng Locket
                0xFFFF0000, // Đỏ
                0xFF00FF00, // Xanh lá
                0xFF0000FF  // Xanh dương
        ));

        ColorPickerAdapter adapter = new ColorPickerAdapter(this, colors, color -> {
            mPhotoEditor.setBrushColor(color);
        });
        rvColors.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvColors.setAdapter(adapter);
    }

    // --- STICKER LOGIC ---
    @Override
    public void onStickerSelected(String url) {

        mPhotoEditor.setBrushDrawingMode(false);

        // Tải ảnh từ URL -> Bitmap -> Add vào Editor
        Glide.with(this).asBitmap().load(url).into(new SimpleTarget<Bitmap>() {
            @Override
            public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                mPhotoEditor.addImage(resource);
            }
        });
    }

    // --- HELPERS UI ---
    private void showPanel(View viewToShow) {
        controlPanel.setVisibility(View.VISIBLE);
        rvColors.setVisibility(View.GONE);
        rvFilters.setVisibility(View.GONE);
        adjustContainer.setVisibility(View.GONE);

        if (viewToShow != null) viewToShow.setVisibility(View.VISIBLE);
    }

    private void hidePanel() {
        controlPanel.setVisibility(View.GONE);
    }

    private void disableBrush() {
        mPhotoEditor.setBrushDrawingMode(false); // Quan trọng: Tắt vẽ để dùng ngón tay zoom/pan
    }

    // --- SAVE LOGIC ---
    private void checkPermissionAndSave() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveImage(); // Android 10+ không cần quyền Write Storage
        } else {
            // Xin quyền cho Android cũ
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, PERMISSION_REQUEST_CODE);
            } else {
                saveImage();
            }
        }
    }

    @SuppressLint("MissingPermission")
    private void saveImage() {
        File file = new File(getExternalCacheDir(), "edited_" + System.currentTimeMillis() + ".png");

        // Cấu hình lưu: Giữ nguyên độ trong suốt
        SaveSettings saveSettings = new SaveSettings.Builder()
                .setClearViewsEnabled(true)
                .setTransparencyEnabled(true)
                .build();

        // Hàm này tự động gộp (merge) tất cả: Ảnh gốc + Filter + Vẽ + Sticker
        mPhotoEditor.saveAsFile(file.getAbsolutePath(), saveSettings, new PhotoEditor.OnSaveListener() {
            @Override
            public void onSuccess(@NonNull String imagePath) {
                Toast.makeText(EditImageActivity.this, "Đã lưu ảnh!", Toast.LENGTH_SHORT).show();

                Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
                // Trả kết quả về Activity trước (ImageDetailActivity)
                // Hoặc upload lên Firestore từ đây
                // Save to Gallery
                com.example.locketbaseapp.utils.ImageUtil.saveImageToGallery(
                        EditImageActivity.this,
                        bitmap,
                        "Locket_Edit_" + System.currentTimeMillis()
                );

                Intent intent = new Intent();
                intent.setData(Uri.fromFile(new File(imagePath)));
                setResult(RESULT_OK, intent);
                finish();
            }

            @Override
            public void onFailure(@NonNull Exception exception) {
                Toast.makeText(EditImageActivity.this, "Lỗi lưu: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}