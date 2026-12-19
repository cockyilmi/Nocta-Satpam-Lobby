package com.nocta.satpamlobby.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Cincin loading: jalur redup + busur gradasi merah-kuning yang berputar. */
public class LoadingRingView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private ValueAnimator spin;
    private float angle = 0f;
    private final float stroke;

    public LoadingRingView(Context c) { this(c, null); }

    public LoadingRingView(Context c, AttributeSet a) {
        super(c, a);
        stroke = 3.5f * getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        track.setColor(0x22FFFFFF);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(stroke);
        arc.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float pad = stroke / 2f + 1f;
        box.set(pad, pad, w - pad, h - pad);
        arc.setShader(new SweepGradient(w / 2f, h / 2f,
                new int[]{0x00D81E1E, 0xFFD81E1E, 0xFFFFC400},
                new float[]{0f, 0.55f, 0.78f}));
    }

    public void start() {
        if (spin != null && spin.isRunning()) return;
        spin = ValueAnimator.ofFloat(0f, 360f);
        spin.setDuration(1100);
        spin.setInterpolator(new LinearInterpolator());
        spin.setRepeatCount(ValueAnimator.INFINITE);
        spin.addUpdateListener(a -> {
            angle = (float) a.getAnimatedValue();
            invalidate();
        });
        spin.start();
    }

    public void stop() {
        if (spin != null) spin.cancel();
        spin = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawOval(box, track);
        c.save();
        c.rotate(angle, getWidth() / 2f, getHeight() / 2f);
        c.drawArc(box, 0f, 280f, false, arc);
        c.restore();
    }
}
