package com.nocta.satpamlobby;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.nocta.satpamlobby.ui.EnhanceFragment;
import com.nocta.satpamlobby.ui.IqcFragment;
import com.nocta.satpamlobby.ui.LoadingRingView;
import com.nocta.satpamlobby.ui.LobbyFragment;
import com.nocta.satpamlobby.ui.NoctaBottomBar;
import com.nocta.satpamlobby.ui.TiktokFragment;

/**
 * Host aktivitas tunggal untuk 3 fitur utama (native, tanpa WebView):
 * Generator Lobby, TikTok Downloader, HD Enhance.
 *
 * Juga menyediakan UI bersama: notifikasi sukses/error di pojok kanan atas
 * dan loading overlay (ikon aplikasi) yang dipakai semua menu.
 */
public class MainActivity extends AppCompatActivity {

    private static final String[] TAGS = {"lobby", "tiktok", "enhance", "iqc"};
    private static final String KEY_TAB = "tab";

    private final Fragment[] fragments = new Fragment[4];
    private int activeIndex = 0;
    private NoctaBottomBar bottomBar;

    private View notifyBanner, loadingOverlay, loadingIcon;
    private TextView notifyIcon, notifyText, loadingText;
    private ObjectAnimator loadingPulse;
    private LoadingRingView loadingRing;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideNotifyRunnable = this::dismissNotify;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        notifyBanner = findViewById(R.id.notifyBanner);
        notifyIcon = findViewById(R.id.notifyIcon);
        notifyText = findViewById(R.id.notifyText);
        loadingOverlay = findViewById(R.id.loadingOverlay);
        loadingIcon = findViewById(R.id.loadingIcon);
        loadingRing = findViewById(R.id.loadingRing);
        loadingText = findViewById(R.id.loadingText);
        notifyBanner.setOnClickListener(v -> {
            handler.removeCallbacks(hideNotifyRunnable);
            dismissNotify();
        });

        findViewById(R.id.btnWaChannel).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.whatsapp_channel_url))));
            } catch (Exception e) {
                notifyError("Tidak bisa membuka WhatsApp");
            }
        });

        if (savedInstanceState != null) activeIndex = savedInstanceState.getInt(KEY_TAB, 0);

        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (int i = 0; i < TAGS.length; i++) {
            Fragment f = fm.findFragmentByTag(TAGS[i]);
            if (f == null) {
                f = i == 0 ? new LobbyFragment() : (i == 1 ? new TiktokFragment()
                        : (i == 2 ? new EnhanceFragment() : new IqcFragment()));
                tx.add(R.id.fragmentContainer, f, TAGS[i]);
            }
            if (i == activeIndex) tx.show(f); else tx.hide(f);
            fragments[i] = f;
        }
        tx.commit();

        bottomBar = findViewById(R.id.bottomBar);
        bottomBar.setSelectedSilently(activeIndex);
        bottomBar.setListener(this::switchTo);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, activeIndex);
    }

    /** Pindah menu dengan animasi geser + fade (arah mengikuti urutan menu). */
    private void switchTo(int index) {
        if (index == activeIndex) return;
        hideKeyboard();
        boolean forward = index > activeIndex;
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(
                        forward ? R.anim.slide_in_right : R.anim.slide_in_left,
                        forward ? R.anim.slide_out_left : R.anim.slide_out_right)
                .hide(fragments[activeIndex])
                .show(fragments[index])
                .commit();
        activeIndex = index;
    }

    private void hideKeyboard() {
        View v = getCurrentFocus();
        if (v != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            v.clearFocus();
        }
    }

    // ---------------- Notifikasi pojok kanan atas ----------------

    public void notifySuccess(String msg) { showNotify(msg, true); }

    public void notifyError(String msg) { showNotify(msg, false); }

    private void showNotify(String msg, boolean success) {
        handler.removeCallbacks(hideNotifyRunnable);
        int color = getResources().getColor(success ? R.color.success : R.color.error_red);
        notifyIcon.setText(success ? "✓" : "!");
        ((GradientDrawable) notifyIcon.getBackground().mutate()).setColor(color);
        ((GradientDrawable) notifyBanner.getBackground().mutate()).setStroke(dp(1.5f), color);
        notifyText.setText(msg);

        notifyBanner.animate().cancel();
        notifyBanner.setVisibility(View.VISIBLE);
        notifyBanner.setAlpha(0f);
        notifyBanner.setTranslationX(dp(48));
        notifyBanner.animate().alpha(1f).translationX(0f).setDuration(280)
                .setInterpolator(new DecelerateInterpolator(1.5f)).start();
        handler.postDelayed(hideNotifyRunnable, success ? 3000 : 5500);
    }

    private void dismissNotify() {
        notifyBanner.animate().cancel();
        notifyBanner.animate().alpha(0f).translationX(dp(48)).setDuration(220)
                .withEndAction(() -> notifyBanner.setVisibility(View.GONE)).start();
    }

    // ---------------- Loading overlay ----------------

    public void showLoading(String text) {
        loadingText.setText(text);
        loadingOverlay.animate().cancel();
        if (loadingOverlay.getVisibility() != View.VISIBLE) {
            loadingOverlay.setAlpha(0f);
            loadingOverlay.setVisibility(View.VISIBLE);
        }
        loadingOverlay.animate().alpha(1f).setDuration(160).start();
        if (loadingPulse == null) {
            loadingPulse = ObjectAnimator.ofPropertyValuesHolder(loadingIcon,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f));
            loadingPulse.setDuration(700);
            loadingPulse.setRepeatMode(ValueAnimator.REVERSE);
            loadingPulse.setRepeatCount(ValueAnimator.INFINITE);
        }
        if (!loadingPulse.isStarted()) loadingPulse.start();
        loadingRing.start();
    }

    public void hideLoading() {
        if (loadingOverlay.getVisibility() != View.VISIBLE) return;
        loadingOverlay.animate().cancel();
        loadingOverlay.animate().alpha(0f).setDuration(180).withEndAction(() -> {
            loadingOverlay.setVisibility(View.GONE);
            if (loadingPulse != null) loadingPulse.cancel();
            loadingRing.stop();
            loadingIcon.setScaleX(1f);
            loadingIcon.setScaleY(1f);
        }).start();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (loadingPulse != null) loadingPulse.cancel();
        super.onDestroy();
    }
}
