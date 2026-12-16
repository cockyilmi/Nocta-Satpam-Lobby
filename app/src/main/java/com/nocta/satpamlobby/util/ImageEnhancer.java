package com.nocta.satpamlobby.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/**
 * HD Enhance foto - 100% offline, tanpa API/server.
 * Upscale (2x/3x/4x) + unsharp mask sederhana (konvolusi 3x3 klasik).
 * Bukan AI super-resolution, cuma scaling halus + penajaman - sesuai
 * pilihan "enhance dasar offline" dari user.
 */
public class ImageEnhancer {

    private static final int MAX_SIDE = 4000; // batas aman supaya tidak OOM di HP

    public static Bitmap enhance(Bitmap src, float scale, float sharpenAmount) {
        int targetW = Math.round(src.getWidth() * scale);
        int targetH = Math.round(src.getHeight() * scale);

        float capScale = Math.min(1f, (float) MAX_SIDE / Math.max(targetW, targetH));
        int w = Math.max(1, Math.round(targetW * capScale));
        int h = Math.max(1, Math.round(targetH * capScale));

        Bitmap scaled = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(scaled);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(src, new Rect(0, 0, src.getWidth(), src.getHeight()),
                new Rect(0, 0, w, h), paint);

        return sharpen(scaled, sharpenAmount);
    }

    private static Bitmap sharpen(Bitmap bitmap, float amount) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] src = new int[w * h];
        bitmap.getPixels(src, 0, w, 0, 0, w, h);
        int[] out = src.clone();

        // Kernel sharpen 3x3 standar: [0,-1,0 / -1,5,-1 / 0,-1,0]
        for (int y = 1; y < h - 1; y++) {
            int rowAbove = (y - 1) * w;
            int row = y * w;
            int rowBelow = (y + 1) * w;
            for (int x = 1; x < w - 1; x++) {
                int center = src[row + x];
                int up = src[rowAbove + x];
                int down = src[rowBelow + x];
                int left = src[row + x - 1];
                int right = src[row + x + 1];

                int a = (center >> 24) & 0xFF;
                int rC = (center >> 16) & 0xFF, gC = (center >> 8) & 0xFF, bC = center & 0xFF;
                int rSum = 5 * rC - ((up >> 16) & 0xFF) - ((down >> 16) & 0xFF) - ((left >> 16) & 0xFF) - ((right >> 16) & 0xFF);
                int gSum = 5 * gC - ((up >> 8) & 0xFF) - ((down >> 8) & 0xFF) - ((left >> 8) & 0xFF) - ((right >> 8) & 0xFF);
                int bSum = 5 * bC - (up & 0xFF) - (down & 0xFF) - (left & 0xFF) - (right & 0xFF);

                int r = clamp(Math.round(rC + (rSum - rC) * amount));
                int g = clamp(Math.round(gC + (gSum - gC) * amount));
                int b = clamp(Math.round(bC + (bSum - bC) * amount));

                out[row + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }

        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        result.setPixels(out, 0, w, 0, 0, w, h);
        return result;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
