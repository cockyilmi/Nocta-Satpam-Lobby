package com.nocta.satpamlobby.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * Preview foto: satu gambar (sebelum enhance) atau Asli / Bandingkan / Sesudah.
 * - Cubit dua jari untuk zoom (1x-8x), geser satu jari untuk menggeser saat di-zoom,
 *   ketuk dua kali untuk zoom cepat / reset.
 * - Mode Bandingkan: tarik garis pembatas (area di sekitar garis) untuk membandingkan.
 */
public class CompareImageView extends View {

    public static final int MODE_ORIGINAL = 0, MODE_COMPARE = 1, MODE_ENHANCED = 2;
    private static final float MAX_ZOOM = 8f;

    private Bitmap original, enhanced;
    private int mode = MODE_COMPARE;
    private float split = 0.5f;

    private float zoom = 1f, panX = 0f, panY = 0f;
    private float lastX, lastY;
    private boolean draggingSplit;

    private final RectF dest = new RectF();
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector doubleTap;

    public CompareImageView(Context c) { this(c, null); }

    public CompareImageView(Context c, AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        linePaint.setColor(0xFFFFFFFF);
        linePaint.setStrokeWidth(2 * d);
        handlePaint.setColor(0xE6FFFFFF);
        arrowPaint.setColor(0xFF6B6B6B);
        pillPaint.setColor(0x80303030);
        pillText.setColor(0xFFFFFFFF);
        pillText.setTextSize(12 * d);
        pillText.setTextAlign(Paint.Align.CENTER);

        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector det) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector det) {
                zoomTo(zoom * det.getScaleFactor(), det.getFocusX(), det.getFocusY());
                return true;
            }
        });
        doubleTap = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (zoom > 1.05f) {
                    zoom = 1f; panX = 0f; panY = 0f;
                    invalidate();
                } else {
                    zoomTo(2.5f, e.getX(), e.getY());
                }
                return true;
            }
        });
    }

    /** enhanced boleh null: berarti hanya menampilkan satu foto (sebelum di-enhance). */
    public void setImages(Bitmap original, Bitmap enhanced) {
        this.original = original;
        this.enhanced = enhanced;
        split = 0.5f;
        zoom = 1f; panX = 0f; panY = 0f;
        invalidate();
    }

    public void setMode(int mode) {
        this.mode = mode;
        invalidate();
    }

    // ---------- transform ----------

    private float sx(float x) { return (x - getWidth() / 2f) * zoom + getWidth() / 2f + panX; }

    private float sy(float y) { return (y - getHeight() / 2f) * zoom + getHeight() / 2f + panY; }

    private void zoomTo(float target, float fx, float fy) {
        float nz = Math.max(1f, Math.min(MAX_ZOOM, target));
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        panX = fx - cx - (fx - cx - panX) * nz / zoom;
        panY = fy - cy - (fy - cy - panY) * nz / zoom;
        zoom = nz;
        clampPan();
        invalidate();
    }

    private void clampPan() {
        computeDest();
        float maxX = Math.max(0f, (dest.width() * zoom - getWidth()) / 2f);
        float maxY = Math.max(0f, (dest.height() * zoom - getHeight()) / 2f);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
        if (zoom <= 1.001f) { panX = 0f; panY = 0f; }
    }

    private void computeDest() {
        Bitmap ref = enhanced != null ? enhanced : original;
        if (ref == null || getWidth() == 0) { dest.setEmpty(); return; }
        float s = Math.min((float) getWidth() / ref.getWidth(), (float) getHeight() / ref.getHeight());
        float w = ref.getWidth() * s, h = ref.getHeight() * s;
        dest.set((getWidth() - w) / 2f, (getHeight() - h) / 2f, (getWidth() + w) / 2f, (getHeight() + h) / 2f);
    }

    // ---------- draw ----------

    @Override
    protected void onDraw(Canvas canvas) {
        if (original == null) return;
        computeDest();
        boolean single = enhanced == null;
        boolean compare = !single && mode == MODE_COMPARE;

        canvas.save();
        canvas.translate(panX, panY);
        canvas.scale(zoom, zoom, getWidth() / 2f, getHeight() / 2f);
        if (single || mode == MODE_ORIGINAL) {
            canvas.drawBitmap(original, null, dest, bmpPaint);
        } else if (mode == MODE_ENHANCED) {
            canvas.drawBitmap(enhanced, null, dest, bmpPaint);
        } else {
            float x = dest.left + split * dest.width();
            canvas.save();
            canvas.clipRect(dest.left, dest.top, x, dest.bottom);
            canvas.drawBitmap(original, null, dest, bmpPaint);
            canvas.restore();
            canvas.save();
            canvas.clipRect(x, dest.top, dest.right, dest.bottom);
            canvas.drawBitmap(enhanced, null, dest, bmpPaint);
            canvas.restore();
        }
        canvas.restore();

        float visLeft = Math.max(0f, sx(dest.left));
        float visRight = Math.min(getWidth(), sx(dest.right));
        float visTop = Math.max(0f, sy(dest.top));
        float visBottom = Math.min(getHeight(), sy(dest.bottom));

        if (compare) {
            float x = sx(dest.left + split * dest.width());
            if (x >= visLeft && x <= visRight) {
                canvas.drawLine(x, visTop, x, visBottom, linePaint);
                float cy = (visTop + visBottom) / 2f;
                float r = 16 * d;
                canvas.drawCircle(x, cy, r, handlePaint);
                Path left = new Path();
                left.moveTo(x - 4 * d, cy - 6 * d);
                left.lineTo(x - 11 * d, cy);
                left.lineTo(x - 4 * d, cy + 6 * d);
                left.close();
                Path right = new Path();
                right.moveTo(x + 4 * d, cy - 6 * d);
                right.lineTo(x + 11 * d, cy);
                right.lineTo(x + 4 * d, cy + 6 * d);
                right.close();
                canvas.drawPath(left, arrowPaint);
                canvas.drawPath(right, arrowPaint);
            }
            pill(canvas, "Asli", visLeft + 8 * d, visTop + 8 * d, true);
            pill(canvas, "Sesudah", visRight - 8 * d, visTop + 8 * d, false);
        } else if (!single) {
            pill(canvas, mode == MODE_ORIGINAL ? "Asli" : "Sesudah", visLeft + 8 * d, visTop + 8 * d, true);
        }
        if (zoom > 1.05f) {
            pill(canvas, String.format(java.util.Locale.US, "%.1fx", zoom), visRight - 8 * d, visBottom - 34 * d, false);
        }
    }

    private void pill(Canvas c, String text, float x, float y, boolean leftAligned) {
        float w = pillText.measureText(text) + 22 * d;
        float h = 26 * d;
        float l = leftAligned ? x : x - w;
        RectF r = new RectF(l, y, l + w, y + h);
        c.drawRoundRect(r, h / 2, h / 2, pillPaint);
        Paint.FontMetrics fm = pillText.getFontMetrics();
        c.drawText(text, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pillText);
    }

    // ---------- touch ----------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (original == null) return super.onTouchEvent(e);
        scaleDetector.onTouchEvent(e);
        doubleTap.onTouchEvent(e);
        boolean compare = enhanced != null && mode == MODE_COMPARE;

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                lastX = e.getX();
                lastY = e.getY();
                computeDest();
                float lineX = sx(dest.left + split * dest.width());
                draggingSplit = compare && Math.abs(e.getX() - lineX) < 28 * d;
                // Biarkan halaman bisa di-scroll kalau jari tidak sedang memegang garis / foto ter-zoom.
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(draggingSplit || zoom > 1.01f);
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                draggingSplit = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                lastX = e.getX();
                lastY = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (scaleDetector.isInProgress() || e.getPointerCount() > 1) {
                    lastX = e.getX();
                    lastY = e.getY();
                    return true;
                }
                if (draggingSplit) {
                    float imgX = (e.getX() - getWidth() / 2f - panX) / zoom + getWidth() / 2f;
                    split = Math.max(0f, Math.min(1f, (imgX - dest.left) / dest.width()));
                    invalidate();
                } else if (zoom > 1.01f) {
                    panX += e.getX() - lastX;
                    panY += e.getY() - lastY;
                    clampPan();
                    invalidate();
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                // Setelah angkat satu jari, lanjutkan geser dengan jari yang tersisa tanpa lompat.
                int up = e.getActionIndex();
                int keep = up == 0 ? 1 : 0;
                lastX = e.getX(keep);
                lastY = e.getY(keep);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                draggingSplit = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return true;
    }
}
