package com.example.locketbaseapp.utils; // Nhớ đổi package name cho đúng project của bạn

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.image.ops.ResizeOp;

import java.io.IOException;
import java.io.InputStream;
import java.nio.MappedByteBuffer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

public class SafeContentChecker {
    private final Context context;
    private List<String> badWords = new ArrayList<>();

    // Model name
    private static final String MODEL_FILE = "nsfw.tflite";

    // Interpreter
    private Interpreter tfliteInterpreter;

    // Thresholds
    private static final float NSFW_THRESHOLD = 0.7f;
    private static final float GORE_THRESHOLD = 0.30f;

    public SafeContentChecker(Context context) {
        this.context = context;
        loadBadWords();
        try {
            // Load model tflite
            MappedByteBuffer tfliteModel = FileUtil.loadMappedFile(context, MODEL_FILE);
            // Initialize Interpreter with default options
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(2); // 2 threads for better speed, lighter load
            tfliteInterpreter = new Interpreter(tfliteModel, options);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // --- 1. CHECK CAPTION ---
    private void loadBadWords() {
        try {
            InputStream is = context.getAssets().open("bad_words.json");
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            String jsonString = new String(buffer, "UTF-8");
            JSONArray jsonArray = new JSONArray(jsonString);
            for (int i = 0; i < jsonArray.length(); i++) {
                badWords.add(jsonArray.getString(i));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public boolean isTextSafe(String input) {
        if (input == null || input.isEmpty()) return true;
        String normalized = Normalizer.normalize(input.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd');

        // Split words for more accurate checking
        String[] words = normalized.split("\\s+");
        for (String word : words) {
            // Remove special characters around the word
            String cleanWord = word.replaceAll("[^a-z0-9]", "");
            if (badWords.contains(cleanWord)) return false;
        }
        return true;
    }

    // --- 2. CHECK IMAGE NSFW ---
    public boolean isImageNSFW(Bitmap bitmap) {
        if (tfliteInterpreter == null) return false; // If model loading fails, allow

        try {
            // A. Prepare input image
            // Model nsfw.tflite của GantMan
            ImageProcessor imageProcessor = new ImageProcessor.Builder()
                    .add(new ResizeOp(224, 224, ResizeOp.ResizeMethod.BILINEAR))
                    .add(new NormalizeOp(0.0f, 255.0f)) // Chia pixel cho 255 để về 0-1
                    .build();

            TensorImage tensorImage = new TensorImage(org.tensorflow.lite.DataType.FLOAT32);
            tensorImage.load(bitmap);
            tensorImage = imageProcessor.process(tensorImage);

            // B. Prepare output buffer
            // Model returns a 2D array [1][5] (1 image, 5 labels)
            float[][] outputBuffer = new float[1][5];

            // C. Run Model
            tfliteInterpreter.run(tensorImage.getBuffer(), outputBuffer);

            // D. Read results
            // The order of labels in this model is FIXED:
            // 0: Drawings, 1: Hentai, 2: Neutral, 3: Porn, 4: Sexy
            float scoreHentai = outputBuffer[0][1];
            float scorePorn = outputBuffer[0][3];
            float scoreSexy = outputBuffer[0][4];

            // If the total sensitive score > threshold -> BLOCK
            if (scorePorn > NSFW_THRESHOLD || scoreHentai > NSFW_THRESHOLD || scoreSexy > NSFW_THRESHOLD) {
                return true;
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    // --- 3. CHECK GORE ---
    public boolean isImageGore(Bitmap bitmap) {
        Bitmap small = Bitmap.createScaledBitmap(bitmap, 100, 100, true);
        int width = small.getWidth();
        int height = small.getHeight();
        int gorePixels = 0;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (isBloodPixel(small.getPixel(x, y))) gorePixels++;
            }
        }
        return ((float) gorePixels / (width * height)) > GORE_THRESHOLD;
    }

    private boolean isBloodPixel(int pixel) {
        float[] hsv = new float[3];
        Color.colorToHSV(pixel, hsv);
        boolean isRed = (hsv[0] >= 0 && hsv[0] <= 20) || (hsv[0] >= 340 && hsv[0] <= 360);
        return isRed && (hsv[1] > 0.5f) && (hsv[2] < 0.8f);
    }
}