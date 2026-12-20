package com.nocta.satpamlobby;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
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
import androidx.core.content.pm.PackageInfoCompat;
import androidx.fragment.app.FragmentTransaction;

import org.json.JSONArray;
import org.json.JSONObject;

import com.nocta.satpamlobby.ui.ChatFragment;
import com.nocta.satpamlobby.ui.EnhanceFragment;
import com.nocta.satpamlobby.ui.LoadingRingView;
import com.nocta.satpamlobby.ui.LobbyFragment;
import com.nocta.satpamlobby.ui.NoctaBottomBar;
import com.nocta.satpamlobby.ui.NotificationsDialog;
import com.nocta.satpamlobby.ui.ProfileFragment;
import com.nocta.satpamlobby.ui.QuotesFragment;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Session;
import com.nocta.satpamlobby.util.Ui;

/**
 * Host aktivitas tunggal: Lobby, Quotes (IQC + Foto Miring), HD Enhance,
 * Global Chat, dan Profil.
 *
 * Juga mengurus: ikon lonceng notifikasi dari owner, dan dialog wajib update APK.
 *
 * Juga menyediakan UI bersama: notifikasi sukses/error di pojok kanan atas
 * dan loading overlay (ikon aplikasi) yang dipakai semua menu.
 */
public class MainActivity extends AppCompatActivity {

    private static final String[] TAGS = {"lobby", "quotes", "enhance", "chat", "profile"};
    private static final String KEY_TAB = "tab";

    private final Fragment[] fragments = new Fragment[5];
    private int activeIndex = 0;
    private NoctaBottomBar bottomBar;

    private View notifyBanner, loadingOverlay, loadingIcon;
    private TextView notifyIcon, notifyText, loadingText;
    private ObjectAnimator loadingPulse;
    private LoadingRingView loadingRing;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideNotifyRunnable = this::dismissNotify;

    // notifikasi dari owner + cek update
    private View bellDot;
    private JSONArray notifItems = new JSONArray();
    private long maxNotifId = 0;
    private long announcedNotifId = 0;
    private Dialog updateDialog;
    private long lastUpdateCheck = 0;
    private final Runnable notifPoll = new Runnable() {
        @Override
        public void run() {
            refreshNotifications();
            handler.postDelayed(this, 60000);
        }
    };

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

        bellDot = findViewById(R.id.bellDot);
        findViewById(R.id.btnBell).setOnClickListener(v -> openNotifications());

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
                switch (i) {
                    case 0: f = new LobbyFragment(); break;
                    case 1: f = new QuotesFragment(); break;
                    case 2: f = new EnhanceFragment(); break;
                    case 3: f = new ChatFragment(); break;
                    default: f = new ProfileFragment(); break;
                }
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

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(notifPoll);
        handler.post(notifPoll);
        long now = System.currentTimeMillis();
        if (now - lastUpdateCheck > 30000) {
            lastUpdateCheck = now;
            checkUpdate();
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(notifPoll);
        super.onPause();
    }

    // ---------------- Notifikasi dari owner (lonceng) ----------------

    /** Ambil daftar notifikasi terbaru dari server (dipanggil tiap 60 detik saat app terbuka). */
    public void refreshNotifications() {
        Api.async("GET", "/api/notifications", null, false, (r, e) -> {
            if (e != null || r == null || isFinishing()) return;
            JSONArray a = r.optJSONArray("items");
            notifItems = a == null ? new JSONArray() : a;
            long seen = Session.lastNotifSeen();
            int unread = 0;
            long newestId = 0;
            String newestTitle = "";
            for (int i = 0; i < notifItems.length(); i++) {
                JSONObject o = notifItems.optJSONObject(i);
                if (o == null) continue;
                long id = o.optLong("id");
                if (id > seen) unread++;
                if (id > newestId) {
                    newestId = id;
                    newestTitle = o.optString("title");
                }
            }
            maxNotifId = newestId;
            bellDot.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
            if (unread > 0 && newestId > announcedNotifId) {
                announcedNotifId = newestId;
                notifySuccess("Notifikasi baru: " + newestTitle);
            }
        });
    }

    private void openNotifications() {
        Session.setLastNotifSeen(maxNotifId);
        bellDot.setVisibility(View.GONE);
        NotificationsDialog.show(this, notifItems, this::refreshNotifications);
    }

    // ---------------- Wajib update APK ----------------

    private void checkUpdate() {
        Api.async("GET", "/api/app-version", null, false, (r, e) -> {
            if (e != null || r == null || isFinishing()) return;
            int latest = r.optInt("versionCode", 0);
            String url = r.optString("url", "");
            if (latest <= 0 || url.isEmpty()) return;
            int current;
            String currentName;
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                current = (int) PackageInfoCompat.getLongVersionCode(pi);
                currentName = pi.versionName;
            } catch (Exception ex) {
                return;
            }
            if (latest > current) {
                showUpdateDialog(r.optString("versionName"), latest, currentName, current,
                        r.optString("notes"), url, r.optBoolean("force", true));
            } else if (updateDialog != null && updateDialog.isShowing()) {
                updateDialog.dismiss();
            }
        });
    }

    private void showUpdateDialog(String newName, int newCode, String curName, int curCode,
                                  String notes, final String url, boolean force) {
        if (updateDialog != null && updateDialog.isShowing()) return;
        View v = getLayoutInflater().inflate(R.layout.dialog_update, null);
        updateDialog = Ui.dialog(this, v, !force);
        ((TextView) v.findViewById(R.id.updVersion)).setText(
                "Versi terbaru " + (newName.isEmpty() ? "" : newName + " ") + "(" + newCode + ")  ·  kamu: "
                        + curName + " (" + curCode + ")");
        TextView n = v.findViewById(R.id.updNotes);
        n.setText(notes);
        n.setVisibility(notes.isEmpty() ? View.GONE : View.VISIBLE);
        v.findViewById(R.id.updMsg).setVisibility(force ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.btnUpdNow).setOnClickListener(x -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException ex) {
                notifyError("Tidak ada aplikasi untuk membuka link update");
            }
        });
        View later = v.findViewById(R.id.btnUpdLater);
        later.setVisibility(force ? View.GONE : View.VISIBLE);
        later.setOnClickListener(x -> updateDialog.dismiss());
        Ui.show(updateDialog, this);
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
