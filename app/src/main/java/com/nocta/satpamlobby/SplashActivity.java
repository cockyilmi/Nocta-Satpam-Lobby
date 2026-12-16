package com.nocta.satpamlobby;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * Loading screen Nocta Satpam Lobby: logo muncul dengan animasi, ring berdenyut,
 * progress bar bergradasi + persentase + teks status, lalu fade ke MainActivity.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long LOADING_DURATION_MS = 2600;

    private static final String[] STATUS = {
            "Menyiapkan lobby...",
            "Memuat aset...",
            "Menyalakan lampu lobby...",
            "Hampir siap..."
    };

    private final List<Animator> running = new ArrayList<>();
    private boolean navigated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View badge = findViewById(R.id.splashBadge);
        View glow = findViewById(R.id.splashGlow);
        View ring1 = findViewById(R.id.splashRing1);
        View ring2 = findViewById(R.id.splashRing2);
        View title = findViewById(R.id.splashTitle);
        View subtitle = findViewById(R.id.splashSubtitle);
        View stripeTop = findViewById(R.id.stripeTop);
        View stripeBottom = findViewById(R.id.stripeBottom);
        View loadingArea = findViewById(R.id.splashLoadingArea);
        ProgressBar progress = findViewById(R.id.splashProgress);
        TextView status = findViewById(R.id.splashStatus);
        TextView percent = findViewById(R.id.splashPercent);

        float d = getResources().getDisplayMetrics().density;

        // ---- Kondisi awal (sebelum animasi masuk) ----
        badge.setScaleX(0f);
        badge.setScaleY(0f);
        glow.setAlpha(0f);
        ring1.setAlpha(0f);
        ring2.setAlpha(0f);
        title.setAlpha(0f);
        title.setTranslationY(24 * d);
        subtitle.setAlpha(0f);
        subtitle.setTranslationY(16 * d);
        loadingArea.setAlpha(0f);
        stripeTop.setTranslationX(260 * d);
        stripeBottom.setTranslationX(-260 * d);

        // ---- Animasi masuk ----
        ObjectAnimator stripeTopIn = ObjectAnimator.ofFloat(stripeTop, View.TRANSLATION_X, 260 * d, 0f);
        stripeTopIn.setDuration(700);
        stripeTopIn.setInterpolator(new DecelerateInterpolator(2f));

        ObjectAnimator stripeBottomIn = ObjectAnimator.ofFloat(stripeBottom, View.TRANSLATION_X, -260 * d, 0f);
        stripeBottomIn.setDuration(700);
        stripeBottomIn.setInterpolator(new DecelerateInterpolator(2f));

        ObjectAnimator badgeX = ObjectAnimator.ofFloat(badge, View.SCALE_X, 0f, 1f);
        ObjectAnimator badgeY = ObjectAnimator.ofFloat(badge, View.SCALE_Y, 0f, 1f);
        ObjectAnimator badgeRot = ObjectAnimator.ofFloat(badge, View.ROTATION, -90f, 0f);
        AnimatorSet badgeIn = new AnimatorSet();
        badgeIn.playTogether(badgeX, badgeY, badgeRot);
        badgeIn.setDuration(650);
        badgeIn.setInterpolator(new OvershootInterpolator(1.6f));

        ObjectAnimator glowIn = ObjectAnimator.ofFloat(glow, View.ALPHA, 0f, 1f);
        glowIn.setDuration(600);

        ObjectAnimator titleAlpha = ObjectAnimator.ofFloat(title, View.ALPHA, 0f, 1f);
        ObjectAnimator titleSlide = ObjectAnimator.ofFloat(title, View.TRANSLATION_Y, 24 * d, 0f);
        AnimatorSet titleIn = new AnimatorSet();
        titleIn.playTogether(titleAlpha, titleSlide);
        titleIn.setDuration(500);
        titleIn.setStartDelay(350);
        titleIn.setInterpolator(new DecelerateInterpolator());

        ObjectAnimator subAlpha = ObjectAnimator.ofFloat(subtitle, View.ALPHA, 0f, 1f);
        ObjectAnimator subSlide = ObjectAnimator.ofFloat(subtitle, View.TRANSLATION_Y, 16 * d, 0f);
        AnimatorSet subIn = new AnimatorSet();
        subIn.playTogether(subAlpha, subSlide);
        subIn.setDuration(500);
        subIn.setStartDelay(550);
        subIn.setInterpolator(new DecelerateInterpolator());

        ObjectAnimator loadingIn = ObjectAnimator.ofFloat(loadingArea, View.ALPHA, 0f, 1f);
        loadingIn.setDuration(400);
        loadingIn.setStartDelay(700);

        AnimatorSet intro = new AnimatorSet();
        intro.playTogether(stripeTopIn, stripeBottomIn, badgeIn, glowIn, titleIn, subIn, loadingIn);
        track(intro);
        intro.start();

        // ---- Denyut ring (gelombang) + glow bernapas, berulang ----
        startPulse(ring1, 0);
        startPulse(ring2, 800);

        ObjectAnimator glowBreath = ObjectAnimator.ofFloat(glow, View.ALPHA, 1f, 0.55f);
        glowBreath.setDuration(1100);
        glowBreath.setStartDelay(700);
        glowBreath.setRepeatMode(ValueAnimator.REVERSE);
        glowBreath.setRepeatCount(ValueAnimator.INFINITE);
        glowBreath.setInterpolator(new AccelerateDecelerateInterpolator());
        track(glowBreath);
        glowBreath.start();

        // ---- Progress + persentase + status ----
        ValueAnimator load = ValueAnimator.ofInt(0, 1000);
        load.setDuration(LOADING_DURATION_MS);
        load.setStartDelay(600);
        // Cepat di awal, melambat mendekati 100% supaya terasa natural.
        load.setInterpolator(new DecelerateInterpolator(1.3f));
        load.addUpdateListener(a -> {
            int v = (int) a.getAnimatedValue();
            progress.setProgress(v);
            percent.setText((v / 10) + "%");
            int idx = Math.min(STATUS.length - 1, (int) (a.getAnimatedFraction() * STATUS.length));
            CharSequence now = STATUS[idx];
            if (!now.equals(status.getText())) status.setText(now);
        });
        load.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (cancelled) return;
                status.setText("Siap!");
                percent.setText("100%");
                goToMain();
            }
        });
        track(load);
        load.start();
    }

    /** Ring yang membesar sambil memudar, diulang terus. */
    private void startPulse(View ring, long delay) {
        ring.setScaleX(1f);
        ring.setScaleY(1f);
        ObjectAnimator sx = ObjectAnimator.ofFloat(ring, View.SCALE_X, 1f, 1.9f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 1f, 1.9f);
        ObjectAnimator al = ObjectAnimator.ofFloat(ring, View.ALPHA, 0.7f, 0f);
        for (ObjectAnimator o : new ObjectAnimator[]{sx, sy, al}) {
            o.setRepeatCount(ValueAnimator.INFINITE);
            o.setRepeatMode(ValueAnimator.RESTART);
        }
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy, al);
        set.setDuration(1600);
        set.setStartDelay(700 + delay);
        set.setInterpolator(new LinearInterpolator());
        track(set);
        set.start();
    }

    private void goToMain() {
        if (navigated || isFinishing()) return;
        navigated = true;
        startActivity(new Intent(this, MainActivity.class));
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void track(Animator a) {
        running.add(a);
    }

    @Override
    protected void onDestroy() {
        for (Animator a : running) a.cancel();
        running.clear();
        super.onDestroy();
    }
}
