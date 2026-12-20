package com.nocta.satpamlobby.ui;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.PorterDuff;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nocta.satpamlobby.R;

/**
 * Bottom bar buatan sendiri: ada bulatan (bubble) kuning di belakang ikon menu
 * yang aktif. Saat pindah menu, bulatan meluncur ke menu tujuan, ikon "pop",
 * dan warna label ikut berganti.
 */
public class NoctaBottomBar extends FrameLayout {

    public interface Listener {
        void onSelected(int index);
    }

    private static final int[] ICONS = {R.drawable.ic_lobby, R.drawable.ic_quote, R.drawable.ic_enhance, R.drawable.ic_chat, R.drawable.ic_profile};
    private static final String[] LABELS = {"Lobby", "Quotes", "Enhance", "Chat", "Profil"};
    private static final int COLOR_ACTIVE_ICON = 0xFF1A0A00;

    private final float d;
    private final int bubbleSize;
    private final View bubble;
    private final LinearLayout row;
    private final ImageView[] icons = new ImageView[ICONS.length];
    private final TextView[] labels = new TextView[ICONS.length];
    private int selected = 0;
    private Listener listener;

    public NoctaBottomBar(Context c) { this(c, null); }

    public NoctaBottomBar(Context c, AttributeSet a) {
        super(c, a);
        d = getResources().getDisplayMetrics().density;
        bubbleSize = Math.round(40 * d);
        setBackgroundColor(getResources().getColor(R.color.nocta_black));

        View topLine = new View(c);
        topLine.setBackgroundColor(0xFF1F1F1F);
        addView(topLine, new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Math.round(d)), Gravity.TOP));

        bubble = new View(c);
        bubble.setBackgroundResource(R.drawable.bg_nav_bubble);
        LayoutParams blp = new LayoutParams(bubbleSize, bubbleSize, Gravity.TOP | Gravity.START);
        blp.topMargin = Math.round(6 * d);
        addView(bubble, blp);

        row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Math.round(70 * d)));

        for (int i = 0; i < ICONS.length; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setClickable(true);
            item.setOnClickListener(v -> select(idx, true, true));

            ImageView icon = new ImageView(c);
            icon.setImageResource(ICONS[i]);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Math.round(22 * d), Math.round(22 * d));
            ilp.topMargin = Math.round(15 * d);
            item.addView(icon, ilp);

            TextView label = new TextView(c);
            label.setText(LABELS[i]);
            label.setTextSize(11f);
            label.setSingleLine(true);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Math.round(13 * d);
            item.addView(label, tlp);

            icons[i] = icon;
            labels[i] = label;
            row.addView(item, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
        applyColors();
    }

    public void setListener(Listener l) { listener = l; }

    public int getSelectedIndex() { return selected; }

    /** Pilih tab tanpa memicu listener (mis. restore state). */
    public void setSelectedSilently(int index) {
        select(index, false, false);
    }

    private float targetX(int index) {
        View item = row.getChildAt(index);
        return item.getLeft() + item.getWidth() / 2f - bubbleSize / 2f;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed) bubble.setTranslationX(targetX(selected)); // posisi awal / rotasi layar
    }

    private void select(int index, boolean animate, boolean notify) {
        if (index == selected && animate) return;
        selected = index;
        applyColors();

        if (!animate || row.getWidth() == 0) {
            bubble.setTranslationX(targetX(index));
        } else {
            ObjectAnimator slide = ObjectAnimator.ofFloat(bubble, View.TRANSLATION_X, targetX(index));
            slide.setDuration(420);
            slide.setInterpolator(new OvershootInterpolator(1.3f));

            // Bulatan sedikit "memipih" saat meluncur lalu kembali normal.
            ObjectAnimator sx = ObjectAnimator.ofFloat(bubble, View.SCALE_X, 1f, 1.25f, 1f);
            ObjectAnimator sy = ObjectAnimator.ofFloat(bubble, View.SCALE_Y, 1f, 0.85f, 1f);
            sx.setDuration(420);
            sy.setDuration(420);

            // Ikon yang dipilih "pop".
            ImageView ic = icons[index];
            ObjectAnimator px = ObjectAnimator.ofFloat(ic, View.SCALE_X, 0.6f, 1.1f);
            ObjectAnimator py = ObjectAnimator.ofFloat(ic, View.SCALE_Y, 0.6f, 1.1f);
            px.setDuration(380);
            py.setDuration(380);
            px.setInterpolator(new OvershootInterpolator(2.2f));
            py.setInterpolator(new OvershootInterpolator(2.2f));

            AnimatorSet set = new AnimatorSet();
            set.playTogether(slide, sx, sy, px, py);
            set.start();
        }
        if (notify && listener != null) listener.onSelected(index);
    }

    private void applyColors() {
        int muted = getResources().getColor(R.color.text_muted);
        int yellow = getResources().getColor(R.color.nocta_yellow);
        for (int i = 0; i < ICONS.length; i++) {
            boolean on = i == selected;
            icons[i].setColorFilter(on ? COLOR_ACTIVE_ICON : muted, PorterDuff.Mode.SRC_IN);
            labels[i].setTextColor(on ? yellow : muted);
            labels[i].setAlpha(on ? 1f : 0.85f);
            if (!on) {
                icons[i].animate().scaleX(1f).scaleY(1f).setDuration(200).start();
            }
        }
    }
}
