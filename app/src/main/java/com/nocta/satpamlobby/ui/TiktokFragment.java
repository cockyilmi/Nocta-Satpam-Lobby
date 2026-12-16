package com.nocta.satpamlobby.ui;

import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.MediaStoreSaver;
import com.nocta.satpamlobby.util.TiktokApi;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TiktokFragment extends BaseFragment {

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private EditText urlInput;
    private LinearLayout resultContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_tiktok, container, false);
        urlInput = root.findViewById(R.id.tiktokUrlInput);
        resultContainer = root.findViewById(R.id.tiktokResultContainer);
        View btnFetch = root.findViewById(R.id.btnFetchTiktok);
        btnFetch.setOnClickListener(v -> doFetch());
        return root;
    }

    private void doFetch() {
        String url = urlInput.getText().toString().trim();
        if (url.isEmpty()) {
            err("Paste link TikTok dulu");
            return;
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            err("Link tidak valid");
            return;
        }

        resultContainer.removeAllViews();
        loading("Mengambil data dari TikTok...");

        bg.execute(() -> {
            try {
                TiktokApi.Result result = TiktokApi.fetch(url);
                mainHandler.post(() -> {
                    loadingOff();
                    renderResult(result);
                    ok("Media ditemukan, pilih yang mau diunduh");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err(e.getMessage() == null ? "Gagal mengambil media" : e.getMessage());
                });
            }
        });
    }

    private void renderResult(TiktokApi.Result result) {
        android.content.Context ctx = requireContext();

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(28, 28, 28, 28);

        if (!result.cover.isEmpty()) {
            ImageView cover = new ImageView(ctx);
            LinearLayout.LayoutParams coverLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(200));
            coverLp.bottomMargin = dp(12);
            cover.setLayoutParams(coverLp);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this).load(result.cover).centerCrop().into(cover);
            card.addView(cover);
        }

        TextView title = new TextView(ctx);
        title.setText(result.title.isEmpty() ? "TikTok" : result.title);
        title.setTextColor(getResources().getColor(R.color.text_primary));
        title.setTextSize(13.5f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = dp(12);
        title.setLayoutParams(titleLp);
        card.addView(title);

        if (!result.hdplay.isEmpty()) {
            card.addView(mediaButton(ctx, "⬇ Video HD (no watermark)", "VIDEO", true,
                    () -> downloadMedia(result.hdplay, "video", "hd")));
        }
        if (!result.play.isEmpty()) {
            card.addView(mediaButton(ctx, "⬇ Video SD (no watermark)", "VIDEO", false,
                    () -> downloadMedia(result.play, "video", "sd")));
        }
        if (!result.music.isEmpty()) {
            card.addView(mediaButton(ctx, "⬇ Audio / Musik", "AUDIO", false,
                    () -> downloadMedia(result.music, "audio", "musik")));
        }

        if (!result.images.isEmpty()) {
            TextView imgTitle = new TextView(ctx);
            imgTitle.setText("Foto / Slideshow (" + result.images.size() + ")");
            imgTitle.setTextColor(getResources().getColor(R.color.text_primary));
            imgTitle.setTextSize(13.5f);
            LinearLayout.LayoutParams imgTitleLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            imgTitleLp.topMargin = dp(8);
            imgTitleLp.bottomMargin = dp(8);
            imgTitle.setLayoutParams(imgTitleLp);
            card.addView(imgTitle);

            LinearLayout grid = new LinearLayout(ctx);
            grid.setOrientation(LinearLayout.HORIZONTAL);
            int shown = Math.min(3, result.images.size());
            for (int i = 0; i < shown; i++) {
                ImageView iv = new ImageView(ctx);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(0, dp(140), 1f);
                ivLp.setMarginEnd(i < shown - 1 ? dp(6) : 0);
                iv.setLayoutParams(ivLp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Glide.with(this).load(result.images.get(i)).centerCrop().into(iv);
                grid.addView(iv);
            }
            card.addView(grid);

            android.widget.Button saveAll = new android.widget.Button(ctx, null,
                    0, R.style.SaveButton);
            saveAll.setText("⬇ Simpan Semua Foto (" + result.images.size() + ")");
            LinearLayout.LayoutParams saveAllLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            saveAllLp.topMargin = dp(10);
            saveAll.setLayoutParams(saveAllLp);
            saveAll.setOnClickListener(v -> downloadAllImages(result.images));
            card.addView(saveAll);
        }

        resultContainer.addView(card);
    }

    private interface Action {
        void run();
    }

    private View mediaButton(android.content.Context ctx, String label, String tag, boolean hd, Action onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(hd ? R.drawable.bg_card_glow : R.drawable.bg_card);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(8);
        row.setLayoutParams(rowLp);

        TextView text = new TextView(ctx);
        text.setText(label);
        text.setTextColor(Color.WHITE);
        text.setTextSize(13.5f);
        text.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        text.setLayoutParams(textLp);

        TextView badge = new TextView(ctx);
        badge.setText(tag);
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(10.5f);
        badge.setBackgroundResource(R.drawable.chip_selected_bg);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));

        row.addView(text);
        row.addView(badge);
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    private void downloadMedia(String url, String type, String label) {
        String mime = type.equals("video") ? "video/mp4" : (type.equals("audio") ? "audio/mpeg" : "image/jpeg");
        String ext = type.equals("video") ? "mp4" : (type.equals("audio") ? "mp3" : "jpg");
        loading("Mengunduh " + label + "...");
        bg.execute(() -> {
            try {
                byte[] bytes = TiktokApi.downloadBytes(url);
                String filename = "tiktok_" + label + "_" + System.currentTimeMillis() + "." + ext;
                boolean saved = MediaStoreSaver.saveBytes(requireContext(), bytes, filename, mime);
                mainHandler.post(() -> {
                    loadingOff();
                    if (saved) ok(label + " tersimpan ke galeri");
                    else err("Gagal menyimpan file");
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal mengunduh: " + e.getMessage());
                });
            }
        });
    }

    private void downloadAllImages(java.util.List<String> images) {
        loading("Menyimpan foto...");
        bg.execute(() -> {
            int okCount = 0;
            for (int i = 0; i < images.size(); i++) {
                try {
                    byte[] bytes = TiktokApi.downloadBytes(images.get(i));
                    String filename = "tiktok_img_" + System.currentTimeMillis() + "_" + (i + 1) + ".jpg";
                    if (MediaStoreSaver.saveBytes(requireContext(), bytes, filename, "image/jpeg")) okCount++;
                } catch (Exception ignored) {
                    // lanjut ke foto berikutnya
                }
            }
            int done = okCount;
            mainHandler.post(() -> {
                loadingOff();
                if (done == images.size()) ok(done + " foto tersimpan ke galeri");
                else if (done > 0) err(done + "/" + images.size() + " foto tersimpan, sisanya gagal");
                else err("Semua foto gagal diunduh");
            });
        });
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
