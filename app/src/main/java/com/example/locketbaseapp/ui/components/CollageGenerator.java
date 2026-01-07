package com.example.locketbaseapp.ui.components;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.List;
import java.util.Random;

public class CollageGenerator {

    public static Bitmap generateCollage(List<Bitmap> bitmaps, int width, int height, int styleMode) {
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Background based on style
        int[] bgColors = {
            Color.parseColor("#FF1493"), // Deep Pink
            Color.parseColor("#000000"), // Black
            Color.parseColor("#4B0082"), // Indigo
            Color.parseColor("#1E90FF"), // Dodger Blue
            Color.parseColor("#FF4500")  // Orange Red
        };
        int bgColor = bgColors[styleMode % bgColors.length];
        canvas.drawColor(bgColor);

        if (bitmaps == null || bitmaps.isEmpty()) return result;

        // Header
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(width / 12f);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        
        canvas.drawText("REWIND 2025", width / 2f, height * 0.1f, textPaint);

        // Choose Layout Strategy
        if (styleMode % 3 == 0) {
             drawGrid(canvas, bitmaps, width, height, paint);
        } else if (styleMode % 3 == 1) {
             drawPolaroids(canvas, bitmaps, width, height, paint);
        } else {
             drawFilmStrip(canvas, bitmaps, width, height, paint);
        }
        
        // Footer
        textPaint.setTextSize(width / 25f);
        canvas.drawText("Locket App", width / 2f, height * 0.96f, textPaint);

        return result;
    }

    private static void drawGrid(Canvas canvas, List<Bitmap> bitmaps, int width, int height, Paint paint) {
        // "Smart Mosaic" - Unequal sizes but neat
        // Pattern: Big top-left, smaller right column, or Big top, smaller bottom row.
        // We'll use a dynamic recursive splitter or fixed patterns based on count.
        int count = bitmaps.size();
        float margin = 20f;
        
        // Defined area for images (between header and footer)
        float startY = height * 0.15f;
        float endY = height * 0.9f;
        float contentHeight = endY - startY;
        
        // Simple Quilt Logic for 3-6 images
        if (count >= 3) {
            // Layout: 1 Big Left, 2 Small Right (if 3)
            // or 1 Big Top, 3 bottom...
            // Let's do a reliable "Big Top Half, Grid Bottom Half" or similar.
            
            float bigHeight = contentHeight * 0.6f;
            if (count > 4) bigHeight = contentHeight * 0.5f;

            // Draw Image 0 (Main Highlight)
            RectF bigRect = new RectF(margin, startY, width - margin, startY + bigHeight);
            drawBitmapCenterCrop(canvas, bitmaps.get(0), bigRect, paint);
            
            // Draw remaining in a grid below
            int remaining = count - 1;
            int cols = remaining >= 3 ? 3 : remaining;
            int rows = (int) Math.ceil((double) remaining / cols);
            
            float smallY = startY + bigHeight + margin;
            float smallH = (contentHeight - bigHeight - (margin * rows)) / rows;
            float smallW = (width - (margin * (cols + 1))) / cols;
            
            for (int i = 0; i < remaining; i++) {
                int row = i / cols;
                int col = i % cols;
                float l = margin + col * (smallW + margin);
                float t = smallY + row * (smallH + margin);
                RectF smallRect = new RectF(l, t, l + smallW, t + smallH);
                drawBitmapCenterCrop(canvas, bitmaps.get(i + 1), smallRect, paint);
            }
        } else {
             // Fallback for 1-2 images (just split horizontal)
             float h = (contentHeight - margin * (count - 1)) / count;
             for (int i = 0; i < count; i++) {
                 RectF r = new RectF(margin, startY + i * (h + margin), width - margin, startY + i * (h + margin) + h);
                 drawBitmapCenterCrop(canvas, bitmaps.get(i), r, paint);
             }
        }
    }

    private static void drawPolaroids(Canvas canvas, List<Bitmap> bitmaps, int width, int height, Paint paint) {
        float startY = height * 0.2f;
        float bottomLimit = height * 0.85f;
        Random r = new Random();
        
        int count = bitmaps.size();
        float stepY = (bottomLimit - startY) / (count + 1); // Distribute vertically

        for (int i = 0; i < count; i++) {
            canvas.save();
             // Random Scatter
            float x = (width * 0.15f) + r.nextFloat() * (width * 0.3f); 
            if (i % 2 == 1) x += width * 0.25f; // zigzag
            
            float y = startY + (i * stepY);
            float rot = -10 + r.nextInt(20); // Less extreme rotation
            
            canvas.translate(x, y);
            canvas.rotate(rot);
            
            // Polariod Frame (Scaled down slightly)
            float pW = 350;
            float pH = 420;
            
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            paint.setShadowLayer(12, 5, 5, Color.parseColor("#55000000"));
            canvas.drawRect(0, 0, pW, pH, paint);
            paint.clearShadowLayer();
            
            // Image
            RectF dest = new RectF(20, 20, pW - 20, pW - 20); // Square photo top
            drawBitmapCenterCrop(canvas, bitmaps.get(i), dest, paint);
            
            // Caption lines?
            // paint.setColor(Color.LTGRAY);
            // canvas.drawRect(30, pH - 40, pW - 30, pH - 35, paint);

            canvas.restore();
        }
    }

    private static void drawFilmStrip(Canvas canvas, List<Bitmap> bitmaps, int width, int height, Paint paint) {
        float contentH = height * 0.75f;
        float startY = height * 0.15f;
        
        float stripWidth = width * 0.85f;
        float stripX = (width - stripWidth) / 2;
        
        paint.setColor(Color.BLACK);
        canvas.drawRect(stripX, startY, stripX + stripWidth, startY + contentH, paint);
        
        // Holes
        paint.setColor(Color.WHITE); 
        float holeSize = 20;
        for (float hy = startY + 10; hy < startY + contentH; hy += 40) {
             canvas.drawRect(stripX + 10, hy, stripX + 10 + holeSize, hy + holeSize, paint);
             canvas.drawRect(stripX + stripWidth - 10 - holeSize, hy, stripX + stripWidth - 10, hy + holeSize, paint);
        }

        // Images inside strip
        int count = Math.min(bitmaps.size(), 4); // Max 4 for strip to fit
        float imgH = (contentH - (count + 1) * 20) / count;
        float imgW = stripWidth - 80; // margins
        float currentY = startY + 20;

         for (int i = 0; i < count; i++) {
             RectF dest = new RectF(stripX + 40, currentY, stripX + stripWidth - 40, currentY + imgH);
             drawBitmapCenterCrop(canvas, bitmaps.get(i), dest, paint);
             currentY += imgH + 20;
         }
    }

    private static void drawBitmapCenterCrop(Canvas canvas, Bitmap bitmap, RectF destRect, Paint paint) {
        if (bitmap == null) return;
        
        float bmpWidth = bitmap.getWidth();
        float bmpHeight = bitmap.getHeight();
        
        float scale;
        float dx = 0, dy = 0;

        if (bmpWidth * destRect.height() > destRect.width() * bmpHeight) {
            scale = destRect.height() / bmpHeight;
            dx = (destRect.width() - bmpWidth * scale) * 0.5f;
        } else {
            scale = destRect.width() / bmpWidth;
            dy = (destRect.height() - bmpHeight * scale) * 0.5f;
        }

        canvas.save();
        canvas.clipRect(destRect);
        canvas.translate(destRect.left + dx, destRect.top + dy);
        canvas.scale(scale, scale);
        canvas.drawBitmap(bitmap, 0, 0, paint);
        canvas.restore();
    }
}
