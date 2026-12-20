package com.nocta.satpamlobby.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.ImageEnhancer;
import com.nocta.satpamlobby.util.MediaStoreSaver;
import com.nocta.satpamlobby.util.VideoEnhancer;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EnhanceFragment extends BaseFragment {

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String> pickPhotoLauncher;
    private ActivityResultLauncher<String> pickVideoLauncher;

    private Uri photoUri, videoUri;
    private Bitmap enhancedPhoto, originalPhoto;
    private float photoScale = 2f;
    private float videoScale = 1.5f;
    private int sharpness = ImageEnhancer.DEFAULT_SHARPNESS;
    private int clarity = ImageEnhancer.DEFAULT_CLARITY;

    private Button subTabPhoto, subTabVideo;
    private LinearLayout panelPhoto, panelVideo, photoPreviewBox;
    private Button scale2x, scale3x, scale4x, scale15x, scale2xVideo;
    private TextView videoStatus;
    private CompareImageView compareView;
    private View modeOriginal, modeCompare, modeEnhanced;
    private View btnPickPhoto, subTabBar, enhanceControls, resultControls, btnClearPhoto, zoomHint;
    private Button btnPickVideo;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickPhotoLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            loadPhoto(uri);
        });
        pickVideoLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            videoUri = uri;
            videoStatus.setText("Video dipilih, tekan \"Enhance Video\".");
            ok("Video dipilih, tekan Enhance Video");
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_enhance, container, false);

        subTabPhoto = root.findViewById(R.id.subTabPhoto);
        subTabVideo = root.findViewById(R.id.subTabVideo);
        panelPhoto = root.findViewById(R.id.panelPhoto);
        panelVideo = root.findViewById(R.id.panelVideo);
        btnPickPhoto = root.findViewById(R.id.btnPickPhoto);
        subTabBar = root.findViewById(R.id.subTabBar);
        enhanceControls = root.findViewById(R.id.enhanceControls);
        resultControls = root.findViewById(R.id.resultControls);
        btnClearPhoto = root.findViewById(R.id.btnClearPhoto);
        zoomHint = root.findViewById(R.id.zoomHint);
        btnPickVideo = root.findViewById(R.id.btnPickVideo);
        scale2x = root.findViewById(R.id.scale2x);
        scale3x = root.findViewById(R.id.scale3x);
        scale4x = root.findViewById(R.id.scale4x);
        scale15x = root.findViewById(R.id.scale15x);
        scale2xVideo = root.findViewById(R.id.scale2xVideo);
        photoPreviewBox = root.findViewById(R.id.photoPreviewBox);
        compareView = root.findViewById(R.id.compareView);
        modeOriginal = root.findViewById(R.id.modeOriginal);
        modeCompare = root.findViewById(R.id.modeCompare);
        modeEnhanced = root.findViewById(R.id.modeEnhanced);
        modeOriginal.setOnClickListener(v -> setViewMode(CompareImageView.MODE_ORIGINAL));
        modeCompare.setOnClickListener(v -> setViewMode(CompareImageView.MODE_COMPARE));
        modeEnhanced.setOnClickListener(v -> setViewMode(CompareImageView.MODE_ENHANCED));
        videoStatus = root.findViewById(R.id.videoStatus);
        Button btnEnhancePhoto = root.findViewById(R.id.btnEnhancePhoto);
        Button btnSavePhoto = root.findViewById(R.id.btnSavePhoto);
        Button btnEnhanceVideo = root.findViewById(R.id.btnEnhanceVideo);

        // State awal (sebelumnya salah ditulis sebagai android:selected di XML)
        subTabPhoto.setSelected(true);
        selectPhotoScale(photoScale);
        selectVideoScale(videoScale);

        // Ketajaman & kejernihan (sama seperti slider di Nocta.html)
        final TextView valSharp = root.findViewById(R.id.valSharp);
        final TextView valClarity = root.findViewById(R.id.valClarity);
        SeekBar seekSharp = root.findViewById(R.id.seekSharp);
        SeekBar seekClarity = root.findViewById(R.id.seekClarity);
        seekSharp.setProgress(sharpness);
        seekClarity.setProgress(clarity);
        valSharp.setText(sharpness + "%");
        valClarity.setText(clarity + "%");
        seekSharp.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            void onValue(int v) {
                sharpness = v;
                valSharp.setText(v + "%");
            }
        });
        seekClarity.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            void onValue(int v) {
                clarity = v;
                valClarity.setText(v + "%");
            }
        });

        subTabPhoto.setOnClickListener(v -> {
            subTabPhoto.setSelected(true);
            subTabVideo.setSelected(false);
            panelPhoto.setVisibility(View.VISIBLE);
            panelVideo.setVisibility(View.GONE);
        });
        subTabVideo.setOnClickListener(v -> {
            subTabPhoto.setSelected(false);
            subTabVideo.setSelected(true);
            panelPhoto.setVisibility(View.GONE);
            panelVideo.setVisibility(View.VISIBLE);
        });

        scale2x.setOnClickListener(v -> selectPhotoScale(2f));
        scale3x.setOnClickListener(v -> selectPhotoScale(3f));
        scale4x.setOnClickListener(v -> selectPhotoScale(4f));
        scale15x.setOnClickListener(v -> selectVideoScale(1.5f));
        scale2xVideo.setOnClickListener(v -> selectVideoScale(2f));

        btnPickPhoto.setOnClickListener(v -> pickPhotoLauncher.launch("image/*"));
        btnPickVideo.setOnClickListener(v -> pickVideoLauncher.launch("video/*"));
        btnEnhancePhoto.setOnClickListener(v -> doEnhancePhoto());
        btnClearPhoto.setOnClickListener(v -> clearPhoto());
        btnSavePhoto.setOnClickListener(v -> doSavePhoto());
        btnEnhanceVideo.setOnClickListener(v -> doEnhanceVideo());

        return root;
    }

    private void selectPhotoScale(float scale) {
        photoScale = scale;
        scale2x.setSelected(scale == 2f);
        scale3x.setSelected(scale == 3f);
        scale4x.setSelected(scale == 4f);
    }

    private void selectVideoScale(float scale) {
        videoScale = scale;
        scale15x.setSelected(scale == 1.5f);
        scale2xVideo.setSelected(scale == 2f);
    }

    private void setViewMode(int mode) {
        compareView.setMode(mode);
        modeOriginal.setBackgroundResource(mode == CompareImageView.MODE_ORIGINAL ? R.drawable.bg_mode_selected : R.drawable.bg_mode_normal);
        modeCompare.setBackgroundResource(mode == CompareImageView.MODE_COMPARE ? R.drawable.bg_mode_selected : R.drawable.bg_mode_normal);
        modeEnhanced.setBackgroundResource(mode == CompareImageView.MODE_ENHANCED ? R.drawable.bg_mode_selected : R.drawable.bg_mode_normal);
    }

    /**
     * Status tampilan foto:
     * 0 = belum ada foto (tab Foto/Video + kartu Pilih Foto tampil)
     * 1 = foto dipilih (preview zoom + pengaturan Enhance + tombol Hapus)
     * 2 = sudah di-enhance (hasil bandingkan + Simpan + tombol Hapus)
     */
    private void showPhotoState(int state) {
        subTabBar.setVisibility(state == 0 ? View.VISIBLE : View.GONE);
        btnPickPhoto.setVisibility(state == 0 ? View.VISIBLE : View.GONE);
        photoPreviewBox.setVisibility(state == 0 ? View.GONE : View.VISIBLE);
        enhanceControls.setVisibility(state == 1 ? View.VISIBLE : View.GONE);
        resultControls.setVisibility(state == 2 ? View.VISIBLE : View.GONE);
        btnClearPhoto.setVisibility(state == 0 ? View.GONE : View.VISIBLE);
    }

    private void loadPhoto(Uri uri) {
        loading("Membuka foto...");
        bg.execute(() -> {
            try {
                Bitmap src = decodeSampledBitmap(requireContext(), uri, 3000);
                mainHandler.post(() -> {
                    photoUri = uri;
                    originalPhoto = src;
                    enhancedPhoto = null;
                    compareView.setImages(src, null);
                    showPhotoState(1);
                    loadingOff();
                    ok("Foto dipilih, atur ukuran lalu tekan Enhance");
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal membuka foto: " + e.getMessage());
                });
            }
        });
    }

    /** Hapus foto: semua kontrol muncul lagi supaya bisa pilih foto lain. */
    private void clearPhoto() {
        photoUri = null;
        originalPhoto = null;
        enhancedPhoto = null;
        compareView.setImages(null, null);
        showPhotoState(0);
    }

    private void doEnhancePhoto() {
        if (originalPhoto == null) {
            err("Pilih foto dulu");
            return;
        }
        loading("Memproses foto...");
        final Bitmap src = originalPhoto;
        bg.execute(() -> {
            try {
                Bitmap result = ImageEnhancer.enhance(src, photoScale, sharpness, clarity);
                mainHandler.post(() -> {
                    if (originalPhoto != src) { // foto sudah dihapus / diganti selama proses
                        loadingOff();
                        return;
                    }
                    enhancedPhoto = result;
                    compareView.setImages(src, result);
                    setViewMode(CompareImageView.MODE_COMPARE);
                    showPhotoState(2);
                    loadingOff();
                    ok("Selesai: " + result.getWidth() + "x" + result.getHeight() + " px");
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal memproses foto: " + e.getMessage());
                });
            }
        });
    }

    private void doSavePhoto() {
        if (enhancedPhoto == null) return;
        loading("Menyimpan...");
        bg.execute(() -> {
            String filename = "nocta_hd_" + System.currentTimeMillis() + ".jpg";
            boolean saved = MediaStoreSaver.saveBitmap(requireContext(), enhancedPhoto, filename,
                    Bitmap.CompressFormat.JPEG, 95);
            mainHandler.post(() -> {
                loadingOff();
                if (saved) ok("Foto HD tersimpan ke galeri");
                else err("Gagal menyimpan foto");
            });
        });
    }

    private void doEnhanceVideo() {
        if (videoUri == null) {
            err("Pilih video dulu");
            return;
        }
        videoStatus.setText("Menyiapkan video...");
        Context ctx = requireContext().getApplicationContext();

        bg.execute(() -> {
            int srcW, srcH;
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(ctx, videoUri);
                srcW = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                srcH = Integer.parseInt(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                retriever.release();
            } catch (Exception e) {
                mainHandler.post(() -> { videoStatus.setText(""); err("Gagal baca info video: " + e.getMessage()); });
                return;
            }

            int targetW = Math.round(srcW * videoScale);
            int targetH = Math.round(srcH * videoScale);
            // batas aman resolusi output supaya tidak gagal di encoder hardware
            int maxSide = 1920;
            float cap = Math.min(1f, (float) maxSide / Math.max(targetW, targetH));
            targetW = evenize(Math.round(targetW * cap));
            targetH = evenize(Math.round(targetH * cap));

            File outFile = new File(ctx.getCacheDir(), "nocta_hd_tmp_" + System.currentTimeMillis() + ".mp4");

            // Lambda butuh variabel final/effectively final, jadi salin dulu.
            final int finalTargetW = targetW, finalTargetH = targetH;
            mainHandler.post(() -> videoStatus.setText("Merender ulang video (" + finalTargetW + "x" + finalTargetH + ")..."));

            mainHandler.post(() -> VideoEnhancer.enhance(ctx, videoUri, outFile, finalTargetW, finalTargetH,
                    new VideoEnhancer.Listener() {
                        @Override
                        public void onSuccess(File outputFile) {
                            bg.execute(() -> {
                                String filename = "nocta_hd_" + System.currentTimeMillis() + ".mp4";
                                boolean ok = MediaStoreSaver.saveExistingFile(ctx, outputFile, filename, "video/mp4");
                                //noinspection ResultOfMethodCallIgnored
                                outputFile.delete();
                                mainHandler.post(() -> {
                                    videoStatus.setText("");
                                    if (ok) ok("Video HD tersimpan ke galeri");
                                    else err("Gagal menyimpan hasil video");
                                });
                            });
                        }

                        @Override
                        public void onFailure(String message) {
                            videoStatus.setText("");
                            err("Gagal enhance video: " + message);
                        }
                    }));
        });
    }

    /** Pastikan lebar/tinggi genap - beberapa encoder video menolak dimensi ganjil. */
    private int evenize(int v) {
        return v % 2 == 0 ? v : v - 1;
    }

    /** Decode bitmap dengan downsample otomatis supaya tidak OOM untuk foto resolusi besar. */
    private Bitmap decodeSampledBitmap(Context ctx, Uri uri, int maxSide) throws Exception {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (java.io.InputStream is1 = ctx.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(is1, null, opts);
        }

        int sample = 1;
        while ((opts.outWidth / sample) > maxSide || (opts.outHeight / sample) > maxSide) {
            sample *= 2;
        }

        BitmapFactory.Options opts2 = new BitmapFactory.Options();
        opts2.inSampleSize = sample;
        try (java.io.InputStream is2 = ctx.getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(is2, null, opts2);
        }
    }

    /** Listener SeekBar yang cukup mengisi onValue(). */
    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        abstract void onValue(int value);

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            onValue(progress);
        }

        @Override
        public void onStartTrackingTouch(SeekBar seekBar) { }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) { }
    }
}
