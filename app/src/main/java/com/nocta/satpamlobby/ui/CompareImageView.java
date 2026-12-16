package com.nocta.satpamlobby.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Preview "Asli / Bandingkan / Sesudah" dengan garis pembatas yang bisa digeser.
 * Kedua bitmap digambar ke area yang sama (fit-center), jadi foto asli ikut
 * diperbesar dan perbedaan ketajamannya langsung kelihatan.
 */
public class CompareImageView extends View {

    public static final int MODE_ORIGINAL = 0, MODE_COMPARE = 1, MODE_ENHANCED = 2;

    private Bitmap original, enhanced;
    private int mode = MODE_COMPARE;
    private float split = 0.5f;

    private final RectF dest = new RectF();
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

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
    }

    public void setImages(Bitmap original, Bitmap enhanced) {
        this.original = original;
        this.enhanced = enhanced;
        split = 0.5f;
        invalidate();
    }

    public void setMode(int mode) {
        this.mode = mode;
        invalidate();
    }

    private void computeDest() {
        Bitmap ref = enhanced != null ? enhanced : original;
        if (ref == null) { dest.setEmpty(); return; }
        float s = Math.min((float) getWidth() / ref.getWidth(), (float) getHeight() / ref.getHeight());
        float w = ref.getWidth() * s, h = ref.getHeight() * s;
        dest.set((getWidth() - w) / 2f, (getHeight() - h) / 2f, (getWidth() + w) / 2f, (getHeight() + h) / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (original == null || enhanced == null) return;
        computeDest();

        if (mode == MODE_ORIGINAL) {
            canvas.drawBitmap(original, null, dest, bmpPaint);
            pill(canvas, "Asli", dest.left + 8 * d, dest.top + 8 * d, true);
            return;
        }
        if (mode == MODE_ENHANCED) {
            canvas.drawBitmap(enhanced, null, dest, bmpPaint);
            pill(canvas, "Sesudah", dest.left + 8 * d, dest.top + 8 * d, true);
            return;
        }

        float x = dest.left + split * dest.width();
        canvas.save();
        canvas.clipRect(dest.left, dest.top, x, dest.bottom);
        canvas.drawBitmap(original, null, dest, bmpPaint);
        canvas.restore();
        canvas.save();
        canvas.clipRect(x, dest.top, dest.right, dest.bottom);
        canvas.drawBitmap(enhanced, null, dest, bmpPaint);
        canvas.restore();

        canvas.drawLine(x, dest.top, x, dest.bottom, linePaint);

        float cy = dest.centerY();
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

        pill(canvas, "Asli", dest.left + 8 * d, dest.top + 8 * d, true);
        pill(canvas, "Sesudah", dest.right - 8 * d, dest.top + 8 * d, false);
    }

    /** Label kecil membulat di pojok atas. leftAligned: x = sisi kiri pill, else sisi kanan. */
    private void pill(Canvas c, String text, float x, float y, boolean leftAligned) {
        float w = pillText.measureText(text) + 22 * d;
        float h = 26 * d;
        float l = leftAligned ? x : x - w;
        RectF r = new RectF(l, y, l + w, y + h);
        c.drawRoundRect(r, h / 2, h / 2, pillPaint);
        Paint.FontMetrics fm = pillText.getFontMetrics();
        c.drawText(text, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, pillText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (mode != MODE_COMPARE || dest.isEmpty()) return super.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                // fall through
            case MotionEvent.ACTION_MOVE:
                split = Math.max(0f, Math.min(1f, (e.getX() - dest.left) / dest.width()));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return true;
    }
}
