package com.nocta.satpamlobby.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.HashMap;
import java.util.Map;

/**
 * Port 1:1 dari logika "fake-ff-v2" (awalnya Node.js + @napi-rs/canvas) ke
 * Android Canvas/Bitmap native, supaya hasilnya identik dengan versi bot asli.
 */
public class LobbyRenderer {

    public static final int LOBBY_COUNT = 30;
    public static final int SQUAD4_LOBBY_COUNT = 17;
    public static final int SQUAD5_LOBBY_COUNT = 24;

    public static final int SOLO_WIDTH = 1920;
    public static final int SOLO_HEIGHT = 3416;

    public static class Slot {
        public float a, b, c, d, centerX;
        public float fontSize;
        public int maxChars;

        Slot(float a, float b, float c, float d, float centerX, float fontSize, int maxChars) {
            this.a = a; this.b = b; this.c = c; this.d = d;
            this.centerX = centerX; this.fontSize = fontSize; this.maxChars = maxChars;
        }

        Slot shifted(float dx) {
            return new Slot(a, b, c + dx, d + dx, centerX + dx, fontSize, maxChars);
        }
    }

    private static final Slot USERNAME_SLOT = new Slot(2650, 2790, 727, 1319, 1009, 85, 20);

    private static final Slot[] SLOTS5 = {
            new Slot(1264, 1347, 489, 898, 694, 57, 20),
            new Slot(1585, 1665, 1078, 1487, 1283, 57, 20),
            new Slot(1881, 1961, 1683, 2087, 1885, 57, 20),
            new Slot(1585, 1666, 2283, 2692, 2488, 57, 20),
            new Slot(1265, 1347, 2890, 3297, 3094, 57, 20),
    };

    private static final Slot[] SLOTS4 = {
            new Slot(1491, 1570, 625, 1034, 830, 57, 20),
            new Slot(1647, 1728, 1360, 1770, 1565, 57, 20),
            new Slot(1490, 1570, 2097, 2505, 2301, 57, 20),
            new Slot(1276, 1358, 2776, 3185, 2981, 57, 20),
    };

    private static final Slot[] SLOTS4_3704 = {
            new Slot(1467, 1549, 625, 1012, 818, 57, 20),
            new Slot(1620, 1702, 1346, 1734, 1540, 57, 20),
            new Slot(1467, 1549, 2070, 2456, 2263, 57, 20),
            new Slot(1257, 1338, 2739, 3126, 2932, 57, 20),
    };

    private static final Slot[] SLOTS4_OVERRIDE_10 = {
            new Slot(1474, 1556, 610, 1004, 807, 57, 20),
            new Slot(1629, 1712, 1343, 1738, 1540, 57, 20),
            new Slot(1474, 1557, 2076, 2471, 2273, 57, 20),
            new Slot(1259, 1341, 2754, 3148, 2951, 57, 20),
    };

    private static final Slot[] SLOTS4_1920 = {
            new Slot(610, 644, 450, 616, 533, 24, 20),
            new Slot(673, 707, 747, 913, 830, 24, 20),
            new Slot(610, 644, 1048, 1214, 1131, 24, 20),
            new Slot(522, 556, 1328, 1494, 1411, 24, 20),
    };

    private static final Slot[] SLOTS5_2612 = {
            new Slot(877, 934, 287, 572, 430, 40, 20),
            new Slot(1098, 1156, 694, 980, 837, 40, 20),
            new Slot(1304, 1362, 1115, 1400, 1258, 40, 20),
            new Slot(1100, 1157, 1535, 1820, 1678, 40, 20),
            new Slot(877, 934, 1958, 2225, 2092, 40, 20),
    };

    private static final Map<Integer, Float> X_OFFSETS4 = new HashMap<>();
    private static final Map<Integer, Float> X_OFFSETS5 = new HashMap<>();

    static {
        X_OFFSETS4.put(9, -255f); X_OFFSETS4.put(11, -272f); X_OFFSETS4.put(12, -255f);
        X_OFFSETS4.put(13, -261f); X_OFFSETS4.put(14, -267f); X_OFFSETS4.put(15, -229f);
        X_OFFSETS4.put(16, -264f); X_OFFSETS4.put(17, -300f);

        X_OFFSETS5.put(5, 18f);
        for (int i = 6; i <= 10; i++) X_OFFSETS5.put(i, 33f);
        for (int i = 11; i <= 18; i++) X_OFFSETS5.put(i, 31f);
        for (int i = 19; i <= 23; i++) X_OFFSETS5.put(i, 15f);
    }

    private final Typeface typeface;

    public LobbyRenderer(Context context) {
        this.typeface = Typeface.createFromAsset(context.getAssets(), "fonts/TeutonNormal.otf");
    }

    public static int clampLobby(int num, int maxCount) {
        if (num < 1 || num > maxCount) {
            return (int) (Math.random() * maxCount) + 1;
        }
        return num;
    }

    public static Slot[] getSquadSlots(String mode, int lobbyNum) {
        Slot[] base;
        float dx;

        if ("squad4".equals(mode)) {
            if (lobbyNum == 10) base = SLOTS4_OVERRIDE_10;
            else if (lobbyNum >= 11) base = SLOTS4_1920;
            else if (lobbyNum >= 7) base = SLOTS4_3704;
            else base = SLOTS4;
            Float off = X_OFFSETS4.get(lobbyNum);
            dx = off == null ? 0f : off;
        } else {
            base = lobbyNum == 24 ? SLOTS5_2612 : SLOTS5;
            if (lobbyNum == 24) dx = 0f;
            else {
                Float off = X_OFFSETS5.get(lobbyNum);
                dx = off == null ? 0f : off;
            }
        }

        if (dx == 0f) return base;
        Slot[] shifted = new Slot[base.length];
        for (int i = 0; i < base.length; i++) shifted[i] = base[i].shifted(dx);
        return shifted;
    }

    /** Render kartu Solo: canvas dipaksa 1920x3416 (persis seperti versi asli). */
    public Bitmap renderSolo(Bitmap background, String username) {
        Bitmap out = Bitmap.createBitmap(SOLO_WIDTH, SOLO_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        drawStretched(canvas, background, SOLO_WIDTH, SOLO_HEIGHT);
        drawGradientUsername(canvas, username, USERNAME_SLOT);
        return out;
    }

    /** Render kartu Squad4/Squad5: canvas = ukuran asli gambar background. */
    public Bitmap renderSquad(Bitmap background, String mode, int lobbyNum, String[] names) {
        int w = background.getWidth();
        int h = background.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(background, 0, 0, null);

        Slot[] slots = getSquadSlots(mode, lobbyNum);
        for (int i = 0; i < slots.length; i++) {
            String name = (names != null && i < names.length && names[i] != null) ? names[i] : "Player";
            drawGradientUsername(canvas, name, slots[i]);
        }
        return out;
    }

    /**
     * Render pakai foto custom dari galeri sebagai background (mode Solo),
     * foto di-center-crop otomatis supaya pas mengisi seluruh kanvas 1920x3416.
     */
    public Bitmap renderCustomBackground(Bitmap customPhoto, String username) {
        Bitmap out = Bitmap.createBitmap(SOLO_WIDTH, SOLO_HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        drawCenterCrop(canvas, customPhoto, SOLO_WIDTH, SOLO_HEIGHT);
        drawGradientUsername(canvas, username, USERNAME_SLOT);
        return out;
    }


    /**
     * Foto lobby custom dari galeri: nickname ditulis TEPAT di bar nickname yang terdeteksi
     * (hasil IgnBarDetector). Foto dipakai apa adanya (tidak di-crop), ukuran dibatasi
     * 3416 px sisi terpanjang supaya aman di memori.
     *
     * @param bar koordinat bar pada foto (piksel foto asli)
     */
    public Bitmap renderCustomOnBar(Bitmap photo, RectF bar, String username) {
        int w = photo.getWidth(), h = photo.getHeight();
        float k = Math.min(1f, 3416f / Math.max(w, h));
        int ow = Math.round(w * k), oh = Math.round(h * k);
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(photo, null, new Rect(0, 0, ow, oh), null);

        float bw = bar.width() * k, bh = bar.height() * k;
        float refScale = bw / IgnBarDetector.REF_BAR_WIDTH_1920; // 1.0 = kanvas 1920 px
        float cx = bar.left * k + IgnBarDetector.NAME_CENTER_X * bw;
        float centerY = bar.top * k + bh / 2f;
        float boxW = 592f * refScale;
        Slot slot = new Slot(centerY - 70f * refScale, centerY + 70f * refScale,
                cx - boxW / 2f, cx + boxW / 2f, cx, 85f * refScale, 20);
        drawGradientUsername(canvas, username, slot);
        return out;
    }

    private void drawStretched(Canvas canvas, Bitmap src, int w, int h) {
        Rect dst = new Rect(0, 0, w, h);
        canvas.drawBitmap(src, null, dst, null);
    }

    private void drawCenterCrop(Canvas canvas, Bitmap src, int targetW, int targetH) {
        float scale = Math.max((float) targetW / src.getWidth(), (float) targetH / src.getHeight());
        float scaledW = src.getWidth() * scale;
        float scaledH = src.getHeight() * scale;
        float left = (targetW - scaledW) / 2f;
        float top = (targetH - scaledH) / 2f;
        RectF dst = new RectF(left, top, left + scaledW, top + scaledH);
        canvas.drawBitmap(src, null, dst, null);
    }

    private void drawGradientUsername(Canvas canvas, String username, Slot slot) {
        if (username == null || username.isEmpty()) return;
        String name = username.length() > slot.maxChars ? username.substring(0, slot.maxChars) : username;

        float boxW = slot.d - slot.c;
        float boxH = slot.b - slot.a;
        float cx = slot.centerX;
        float centerY = slot.a + boxH / 2f;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(typeface);
        paint.setTextAlign(Paint.Align.CENTER);

        float size = slot.fontSize;
        paint.setTextSize(size);
        while (size > 6 && paint.measureText(name) > boxW) {
            size -= 1;
            paint.setTextSize(size);
        }

        float textW = paint.measureText(name);
        float gradX1 = cx - textW / 2f;
        float gradX2 = cx + textW / 2f;
        if (gradX2 <= gradX1) gradX2 = gradX1 + 1;

        Shader shader = new LinearGradient(
                gradX1, centerY, gradX2, centerY,
                new int[]{
                        Color.parseColor("#FFFDE7"),
                        Color.parseColor("#FFE57F"),
                        Color.parseColor("#FFB300"),
                        Color.parseColor("#FF8F00"),
                },
                new float[]{0f, 0.35f, 0.7f, 1f},
                Shader.TileMode.CLAMP);
        paint.setShader(shader);

        float scale = size / 85f;
        paint.setShadowLayer(8 * scale, 3 * scale, 4 * scale, Color.argb(180, 0, 0, 0));

        // Baseline vertikal tengah: Android Paint tidak punya "middle baseline"
        // otomatis seperti Canvas web, jadi dihitung manual dari font metrics.
        Paint.FontMetrics fm = paint.getFontMetrics();
        float baselineY = centerY - (fm.ascent + fm.descent) / 2f;

        canvas.drawText(name, cx, baselineY, paint);
        paint.setShader(null);
    }
}
