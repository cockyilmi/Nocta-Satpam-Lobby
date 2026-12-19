package com.nocta.satpamlobby.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

/**
 * HD Enhance foto - 100% offline, tanpa API/server.
 *
 * Alur: upscale bertahap (maks 2x per langkah supaya tepi lebih halus daripada
 * lompatan besar sekaligus) -> sedikit tambah saturasi -> unsharp mask
 * (detail = asli - versi blur, ditambahkan balik) dengan ambang kecil supaya
 * noise/kompresi JPEG tidak ikut dipertajam.
 *
 * Ini bukan AI super-resolution: detail yang memang tidak ada di foto asli
 * tidak bisa "dikarang". Hasilnya = lebih besar, lebih tajam, lebih bersih.
 */
public class ImageEnhancer {

    private static final int MAX_SIDE = 3600; // batas aman supaya tidak OOM di HP

    public static Bitmap enhance(Bitmap src, float scale, float sharpenAmount) {
        int targetW = Math.round(src.getWidth() * scale);
        int targetH = Math.round(src.getHeight() * scale);
        float cap = Math.min(1f, (float) MAX_SIDE / Math.max(targetW, targetH));
        int w = Math.max(1, Math.round(targetW * cap));
        int h = Math.max(1, Math.round(targetH * cap));

        Bitmap cur = src;
        boolean curIsSrc = true;
        // Naik bertahap, maksimal 2x per langkah.
        while (cur.getWidth() * 2 < w || cur.getHeight() * 2 < h) {
            Bitmap next = drawScaled(cur, cur.getWidth() * 2, cur.getHeight() * 2, false);
            if (!curIsSrc) cur.recycle();
            cur = next;
            curIsSrc = false;
        }
        Bitmap scaled = drawScaled(cur, w, h, true); // langkah terakhir + warna
        if (!curIsSrc) cur.recycle();

        unsharp(scaled, Math.max(2, Math.round(scale)), sharpenAmount);
        return scaled;
    }

    private static Bitmap drawScaled(Bitmap src, int w, int h, boolean colorBoost) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        if (colorBoost) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(1.08f);
            paint.setColorFilter(new ColorMatrixColorFilter(cm));
        }
        canvas.drawBitmap(src, new android.graphics.Rect(0, 0, src.getWidth(), src.getHeight()),
                new android.graphics.Rect(0, 0, w, h), paint);
        return out;
    }

    /**
     * Unsharp mask hemat memori: versi blur dibuat dengan mengecilkan bitmap
     * (k x) lalu disampel bilinear per piksel, jadi tidak butuh array penuh kedua.
     */
    private static void unsharp(Bitmap bmp, int k, float amount) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int sw = Math.max(2, w / k), sh = Math.max(2, h / k);
        Bitmap smallBmp = Bitmap.createScaledBitmap(bmp, sw, sh, true);
        int[] small = new int[sw * sh];
        smallBmp.getPixels(small, 0, sw, 0, 0, sw, sh);
        smallBmp.recycle();

        final int threshold = 3;
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            bmp.getPixels(row, 0, w, 0, y, w, 1);
            float fy = Math.max(0f, Math.min(sh - 1f, (y + 0.5f) * sh / h - 0.5f));
            int y0 = (int) fy, y1 = Math.min(sh - 1, y0 + 1);
            float wy = fy - y0;
            for (int x = 0; x < w; x++) {
                float fx = Math.max(0f, Math.min(sw - 1f, (x + 0.5f) * sw / w - 0.5f));
                int x0 = (int) fx, x1 = Math.min(sw - 1, x0 + 1);
                float wx = fx - x0;

                int p00 = small[y0 * sw + x0], p10 = small[y0 * sw + x1];
                int p01 = small[y1 * sw + x0], p11 = small[y1 * sw + x1];

                int c = row[x];
                int a = (c >>> 24);
                int r = sharpCh((c >> 16) & 0xFF, blur(p00 >> 16, p10 >> 16, p01 >> 16, p11 >> 16, wx, wy), amount, threshold);
                int g = sharpCh((c >> 8) & 0xFF, blur(p00 >> 8, p10 >> 8, p01 >> 8, p11 >> 8, wx, wy), amount, threshold);
                int b = sharpCh(c & 0xFF, blur(p00, p10, p01, p11, wx, wy), amount, threshold);
                row[x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
            bmp.setPixels(row, 0, w, 0, y, w, 1);
        }
    }

    private static float blur(int a, int b, int c, int d, float wx, float wy) {
        float top = (a & 0xFF) * (1 - wx) + (b & 0xFF) * wx;
        float bot = (c & 0xFF) * (1 - wx) + (d & 0xFF) * wx;
        return top * (1 - wy) + bot * wy;
    }

    private static int sharpCh(int orig, float blurred, float amount, int threshold) {
        float d = orig - blurred;
        if (Math.abs(d) < threshold) return orig;
        int v = Math.round(orig + d * amount);
        return v < 0 ? 0 : Math.min(255, v);
    }
}
