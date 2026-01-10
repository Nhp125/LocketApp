package com.example.locketbaseapp.utils;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.widget.Toast;

import com.example.locketbaseapp.R;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStream;

public class ImageUtil {
    public static String convertBitmapToBase64(Bitmap bitmap) {
        if (bitmap == null) return "";

        // Resize image for capacity optimization
        int maxWidth = 1024;
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width > maxWidth) {
            height = (int) ((float) height * ((float) maxWidth / width));
            width = maxWidth;
            bitmap = Bitmap.createScaledBitmap(bitmap, width, height, true);
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        // Compress JPEG 80%
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream);
        byte[] byteArray = outputStream.toByteArray();

        return Base64.encodeToString(byteArray, Base64.NO_WRAP);
    }
    public static Bitmap getResizedBitmapFromFile(File file) {
        try {
            if (file == null || !file.exists()) return null;

            String filePath = file.getAbsolutePath();

            // 1. Chỉ đọc kích thước ảnh (không load vào RAM)
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(filePath, options);

            // 2. Tính toán tỉ lệ nén (sample size)
            // Resize về chiều rộng khoảng 1024px là đẹp cho AI
            final int REQUIRED_WIDTH = 1024;
            int scale = 1;
            while (options.outWidth / scale / 2 >= REQUIRED_WIDTH) {
                scale *= 2;
            }

            // 3. Đọc ảnh thật vào RAM với tỉ lệ nén
            BitmapFactory.Options options2 = new BitmapFactory.Options();
            options2.inSampleSize = scale;
            Bitmap scaledBitmap = BitmapFactory.decodeFile(filePath, options2);

            if (scaledBitmap == null) return null;

            // 4. Xử lý xoay ảnh (Exif) - Cực kỳ quan trọng với Samsung/Pixel
            ExifInterface exif = new ExifInterface(filePath);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED);

            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;
            }

            // Tạo Bitmap cuối cùng đã xoay
            return Bitmap.createBitmap(scaledBitmap, 0, 0, scaledBitmap.getWidth(), scaledBitmap.getHeight(), matrix, true);

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    public static void saveImageToGallery(Context context, Bitmap bitmap, String title) {
        OutputStream fos;
        try {
            // Tạo tên file duy nhất
            String fileName = "Sticker_" + System.currentTimeMillis() + ".png";

            // Cấu hình thông tin file
            ContentValues contentValues = new ContentValues();
            contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");

            // Tạo folder riêng (Android 10+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LocketStickers");
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 1); // Đang ghi
            }

            // Insert vào MediaStore
            Uri imageUri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues);

            if (imageUri != null) {
                fos = context.getContentResolver().openOutputStream(imageUri);

                // Nén và lưu (PNG để giữ nền trong suốt)
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                if (fos != null) fos.close();

                // Báo xong (Android 10+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear();
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    context.getContentResolver().update(imageUri, contentValues, null, null);
                }

                Toast.makeText(context, context.getString(R.string.image_saved_to_gallery), Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(context, context.getString(R.string.error_save_image, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }
}