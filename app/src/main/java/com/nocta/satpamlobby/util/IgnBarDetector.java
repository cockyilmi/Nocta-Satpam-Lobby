package com.nocta.satpamlobby.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.RectF;

import java.io.InputStream;

/**
 * Mendeteksi "bar nickname" (bar emas dengan bendera di kiri dan lencana rank di kanan)
 * pada screenshot lobby Free Fire.
 *
 * Cara kerja: template matching (NCC) pada peta "keemasan" (R - B), multi-skala,
 * hanya di separuh bawah foto. Skor >= THRESHOLD berarti bar terlihat dan nama
 * bisa langsung ditulis; di bawah itu berarti bar tidak terlihat.
 *
 * Hasil uji pada screenshot asli: foto dengan bar terlihat skor 0.89-0.99,
 * foto tanpa bar (terpotong / zoom / bagian atas saja) skor di bawah 0.80.
 */
public class IgnBarDetector {

    public static final float THRESHOLD = 0.85f;

    // Posisi nama relatif terhadap bar (diukur dari screenshot asli).
    public static final float NAME_CENTER_X = 0.517f; // dari kiri bar
    // Lebar bar pada kanvas referensi 1920 px = 1041 px (dipakai untuk menskalakan font).
    public static final float REF_BAR_WIDTH_1920 = 1041f;
    // Lebar template terhadap lebar foto referensi (1448 px).
    private static final float TEMPLATE_WIDTH_FRAC = 777f / 1448f;

    private static final int SEARCH_W = 320;
    private static final float[] SCALES = {0.75f, 0.85f, 0.95f, 1.0f, 1.08f, 1.18f, 1.3f, 1.4f};

    public static class Result {
        public boolean found;
        public float score;
        public RectF bar = new RectF(); // koordinat piksel pada foto asli
    }

    public static Result detect(Context ctx, Bitmap photo) {
        Result res = new Result();
        float[] tpl;
        int tplW, tplH;
        try (InputStream in = ctx.getAssets().open("lobby_bar_template.png")) {
            Bitmap tb = BitmapFactory.decodeStream(in);
            tplW = tb.getWidth();
            tplH = tb.getHeight();
            tpl = gold(tb);
            tb.recycle();
        } catch (Exception e) {
            return res;
        }

        int pw = photo.getWidth(), ph = photo.getHeight();
        float s = (float) SEARCH_W / pw;
        int sw = SEARCH_W, sh = Math.max(1, Math.round(ph * s));
        Bitmap small = Bitmap.createScaledBitmap(photo, sw, sh, true);
        float[] g = gold(small);
        small.recycle();

        int yMin = sh / 2;
        float bestScore = -1f;
        int bestX = 0, bestY = 0, bestW = 0, bestH = 0;
        float[] bestT = null;
        double bestMean = 0, bestNorm = 1;

        for (float k : SCALES) {
            int tw = Math.round(TEMPLATE_WIDTH_FRAC * sw * k);
            int th = Math.round((float) tplH / tplW * tw);
            if (tw < 20 || tw >= sw || th < 4 || th >= sh - yMin) continue;
            float[] t = resize(tpl, tplW, tplH, tw, th);

            double tMean = 0;
            for (float v : t) tMean += v;
            tMean /= t.length;
            double tVar = 0;
            for (float v : t) tVar += (v - tMean) * (v - tMean);
            if (tVar < 1e-3) continue;
            double tNorm = Math.sqrt(tVar);

            // Pencarian kasar (langkah 2 px), lalu dirapikan di sekitar hasil terbaik.
            for (int y = yMin; y + th <= sh; y += 2) {
                for (int x = 0; x + tw <= sw; x += 2) {
                    float score = ncc(g, sw, x, y, t, tw, th, tMean, tNorm);
                    if (score > bestScore) {
                        bestScore = score;
                        bestX = x; bestY = y; bestW = tw; bestH = th;
                        bestT = t; bestMean = tMean; bestNorm = tNorm;
                    }
                }
            }
        }

        if (bestT != null) {
            int cx0 = bestX, cy0 = bestY;
            for (int y = cy0 - 1; y <= cy0 + 1; y++) {
                for (int x = cx0 - 1; x <= cx0 + 1; x++) {
                    if (x < 0 || y < yMin || x + bestW > sw || y + bestH > sh) continue;
                    float score = ncc(g, sw, x, y, bestT, bestW, bestH, bestMean, bestNorm);
                    if (score > bestScore) {
                        bestScore = score;
                        bestX = x; bestY = y;
                    }
                }
            }
        }

        res.score = bestScore;
        if (bestScore >= THRESHOLD) {
            res.found = true;
            res.bar.set(bestX / s, bestY / s, (bestX + bestW) / s, (bestY + bestH) / s);
        }
        return res;
    }

    private static float ncc(float[] g, int sw, int x, int y, float[] t, int tw, int th,
                             double tMean, double tNorm) {
        int n = tw * th;
        double sum = 0, sumSq = 0, cross = 0;
        for (int j = 0; j < th; j++) {
            int gi = (y + j) * sw + x;
            int ti = j * tw;
            for (int i = 0; i < tw; i++) {
                float gv = g[gi + i];
                sum += gv;
                sumSq += gv * gv;
                cross += gv * (t[ti + i] - tMean);
            }
        }
        double gVar = sumSq - sum * sum / n;
        if (gVar < 1e-3) return -1f;
        return (float) (cross / (Math.sqrt(gVar) * tNorm));
    }

    /** Peta keemasan: R - B (dijepit 0..255). */
    private static float[] gold(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        float[] out = new float[w * h];
        for (int i = 0; i < px.length; i++) {
            int v = ((px[i] >> 16) & 0xFF) - (px[i] & 0xFF);
            out[i] = v < 0 ? 0 : v;
        }
        return out;
    }

    /** Resize area-average sederhana (cukup untuk template kecil). */
    private static float[] resize(float[] src, int sw, int sh, int dw, int dh) {
        float[] out = new float[dw * dh];
        for (int y = 0; y < dh; y++) {
            int y0 = y * sh / dh, y1 = Math.max(y0 + 1, (y + 1) * sh / dh);
            for (int x = 0; x < dw; x++) {
                int x0 = x * sw / dw, x1 = Math.max(x0 + 1, (x + 1) * sw / dw);
                float acc = 0;
                int cnt = 0;
                for (int j = y0; j < y1 && j < sh; j++)
                    for (int i = x0; i < x1 && i < sw; i++) {
                        acc += src[j * sw + i];
                        cnt++;
                    }
                out[y * dw + x] = cnt == 0 ? 0 : acc / cnt;
            }
        }
        return out;
    }
}
