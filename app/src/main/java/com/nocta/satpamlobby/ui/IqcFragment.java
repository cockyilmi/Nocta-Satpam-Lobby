package com.nocta.satpamlobby.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.IqcApi;
import com.nocta.satpamlobby.util.MediaStoreSaver;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Menu IQC Generator (native): isi pesan, pilih provider, jam & baterai, lalu generate. */
public class IqcFragment extends BaseFragment {

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private EditText iqcText, iqcJam, iqcBaterai;
    private LinearLayout resultBox;
    private ImageView iqcImage;
    private final Button[] providerButtons = new Button[IqcApi.PROVIDERS.length];
    private String provider = IqcApi.PROVIDERS[0];

    private byte[] resultBytes = null;
    private String resultUrl = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_iqc, container, false);
        iqcText = root.findViewById(R.id.iqcText);
        iqcJam = root.findViewById(R.id.iqcJam);
        iqcBaterai = root.findViewById(R.id.iqcBaterai);
        resultBox = root.findViewById(R.id.iqcResultBox);
        iqcImage = root.findViewById(R.id.iqcImage);

        LinearLayout row1 = root.findViewById(R.id.providerRow1);
        LinearLayout row2 = root.findViewById(R.id.providerRow2);
        for (int i = 0; i < IqcApi.PROVIDERS.length; i++) {
            final String name = IqcApi.PROVIDERS[i];
            Button b = new Button(requireContext(), null, 0, R.style.ChipButton);
            b.setText(name);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 3 != 2) lp.setMarginEnd(dp(8));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> selectProvider(name));
            providerButtons[i] = b;
            (i < 3 ? row1 : row2).addView(b);
        }
        selectProvider(provider);

        root.findViewById(R.id.btnIqcGenerate).setOnClickListener(v -> doGenerate());
        root.findViewById(R.id.btnIqcSave).setOnClickListener(v -> doSave());
        root.findViewById(R.id.btnIqcCopy).setOnClickListener(v -> doCopy());
        return root;
    }

    private void selectProvider(String name) {
        provider = name;
        for (int i = 0; i < providerButtons.length; i++) {
            providerButtons[i].setSelected(IqcApi.PROVIDERS[i].equals(name));
        }
    }

    private void doGenerate() {
        String text = iqcText.getText().toString().trim();
        String jam = iqcJam.getText().toString().trim();
        String baterai = iqcBaterai.getText().toString().trim();
        if (text.isEmpty()) {
            err("Harap masukkan teks pesan terlebih dahulu!");
            return;
        }
        if (jam.isEmpty()) jam = "12:00";
        int bat = 80;
        try {
            if (!baterai.isEmpty()) bat = Math.max(1, Math.min(100, Integer.parseInt(baterai)));
        } catch (NumberFormatException ignored) {
            // pakai default 80
        }
        final String fJam = jam, fBat = String.valueOf(bat), fText = text;

        loading("Membuat IQC...");
        bg.execute(() -> {
            try {
                String url = IqcApi.buildUrl(fText, provider, fJam, fBat);
                byte[] data = IqcApi.fetch(url);
                Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bmp == null) throw new java.io.IOException("Server tidak mengirim gambar yang valid");
                mainHandler.post(() -> {
                    resultBytes = data;
                    resultUrl = url;
                    iqcImage.setImageBitmap(bmp);
                    resultBox.setVisibility(View.VISIBLE);
                    loadingOff();
                    ok("IQC berhasil dibuat");
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal membuat IQC: " + (e.getMessage() == null ? "coba lagi nanti" : e.getMessage()));
                });
            }
        });
    }

    private void doSave() {
        if (resultBytes == null) return;
        final byte[] data = resultBytes;
        loading("Menyimpan...");
        bg.execute(() -> {
            boolean saved;
            try {
                saved = MediaStoreSaver.saveBytes(requireContext(), data,
                        "nocta_iqc_" + System.currentTimeMillis() + ".png", "image/png");
            } catch (Exception e) {
                saved = false;
            }
            final boolean fSaved = saved;
            mainHandler.post(() -> {
                loadingOff();
                if (fSaved) ok("IQC tersimpan ke galeri");
                else err("Gagal menyimpan IQC");
            });
        });
    }

    private void doCopy() {
        if (resultUrl == null) return;
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            err("Gagal menyalin link");
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText("IQC", resultUrl));
        ok("Link gambar berhasil disalin");
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
