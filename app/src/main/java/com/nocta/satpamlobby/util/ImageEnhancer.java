package com.nocta.satpamlobby.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/**
 * HD Enhance foto - 100% offline, tanpa API/server.
 *
 * Algoritma sama dengan Nocta.html (Foto HD):
 *  1. Upscale kualitas tinggi (bertahap, maks 2x per langkah) sampai batas 3840 px sisi terpanjang.
 *  2. Sharpen konvolusi 3x3:  piksel + k * (4*piksel - atas - bawah - kiri - kanan),
 *     k = ketajaman/100 * 0.85  (default ketajaman 45).
 *  3. Kejernihan (clarity): kontras di sekitar abu-abu tengah, faktor = 1 + kejernihan/100 * 0.38
 *     (default kejernihan 30).
 *
 * Ini bukan AI super-resolution: detail yang memang tidak ada di foto asli tidak bisa "dikarang".
 */
public class ImageEnhancer {

    public static final int DEFAULT_SHARPNESS = 45;
    public static final int DEFAULT_CLARITY = 30;

    private static final int MAX_SIDE = 3840; // sama dengan batas versi HTML

    public static Bitmap enhance(Bitmap src, float scale) {
        return enhance(src, scale, DEFAULT_SHARPNESS, DEFAULT_CLARITY);
    }

    /** @param sharpness 0..100, @param clarity 0..100 */
    public static Bitmap enhance(Bitmap src, float scale, int sharpness, int clarity) {
        int targetW = Math.round(src.getWidth() * scale);
        int targetH = Math.round(src.getHeight() * scale);
        float cap = Math.min(1f, (float) MAX_SIDE / Math.max(targetW, targetH));
        int w = Math.max(1, Math.round(targetW * cap));
        int h = Math.max(1, Math.round(targetH * cap));

        Bitmap cur = src;
        boolean curIsSrc = true;
        // Naik bertahap, maksimal 2x per langkah (tepi lebih halus daripada lompatan besar sekaligus).
        while (cur.getWidth() * 2 < w || cur.getHeight() * 2 < h) {
            Bitmap next = drawScaled(cur, cur.getWidth() * 2, cur.getHeight() * 2);
            if (!curIsSrc) cur.recycle();
            cur = next;
            curIsSrc = false;
        }
        Bitmap scaled = drawScaled(cur, w, h);
        if (!curIsSrc) cur.recycle();

        float sharpAmt = Math.max(0, Math.min(100, sharpness)) / 100f * 0.85f;
        float clarityAmt = Math.max(0, Math.min(100, clarity)) / 100f * 0.38f;
        sharpenAndClarity(scaled, sharpAmt, clarityAmt);
        return scaled;
    }

    private static Bitmap drawScaled(Bitmap src, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        canvas.drawBitmap(src, new Rect(0, 0, src.getWidth(), src.getHeight()), new Rect(0, 0, w, h), paint);
        return out;
    }

    /**
     * Sharpen 3x3 + clarity, dikerjakan baris demi baris (hemat memori: hanya 4 baris di RAM).
     * Tepi gambar memakai tetangga yang dijepit, sama seperti versi HTML.
     */
    private static void sharpenAndClarity(Bitmap bmp, float sharpAmt, float clarityAmt) {
        if (sharpAmt <= 0f && clarityAmt <= 0f) return;
        int w = bmp.getWidth(), h = bmp.getHeight();
        final float cFactor = 1f + clarityAmt;

        int[] prev = new int[w], cur = new int[w], next = new int[w], out = new int[w];
        bmp.getPixels(cur, 0, w, 0, 0, w, 1);
        System.arraycopy(cur, 0, prev, 0, w);               // baris paling atas: tetangga atas = diri sendiri
        if (h > 1) bmp.getPixels(next, 0, w, 0, 1, w, 1);
        else System.arraycopy(cur, 0, next, 0, w);

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int xl = x > 0 ? x - 1 : x;
                int xr = x < w - 1 ? x + 1 : x;
                int c = cur[x], up = prev[x], dn = next[x], lt = cur[xl], rt = cur[xr];
                out[x] = (c & 0xFF000000)
                        | (channel(c, up, dn, lt, rt, 16, sharpAmt, cFactor) << 16)
                        | (channel(c, up, dn, lt, rt, 8, sharpAmt, cFactor) << 8)
                        | channel(c, up, dn, lt, rt, 0, sharpAmt, cFactor);
            }
            bmp.setPixels(out, 0, w, 0, y, w, 1);

            // geser jendela 3 baris (baris asli yang sudah dibaca tidak berubah)
            int[] t = prev;
            prev = cur;
            cur = next;
            next = t;
            if (y + 2 < h) bmp.getPixels(next, 0, w, 0, y + 2, w, 1);
            else System.arraycopy(cur, 0, next, 0, w);      // baris paling bawah: tetangga bawah = diri sendiri
        }
    }

    private static int channel(int c, int up, int dn, int lt, int rt, int shift, float a, float cf) {
        int v = (c >> shift) & 0xFF;
        float f = v;
        if (a > 0f) {
            f = v + a * (4f * v - ((up >> shift) & 0xFF) - ((dn >> shift) & 0xFF)
                    - ((lt >> shift) & 0xFF) - ((rt >> shift) & 0xFF));
        }
        float n = f / 255f;
        if (n < 0f) n = 0f; else if (n > 1f) n = 1f;
        if (cf != 1f) n = (n - 0.5f) * cf + 0.5f;
        int o = Math.round(n * 255f);
        return o < 0 ? 0 : Math.min(255, o);
    }
}
