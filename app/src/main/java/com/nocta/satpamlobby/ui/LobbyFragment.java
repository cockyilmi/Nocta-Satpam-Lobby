package com.nocta.satpamlobby.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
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
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.IgnBarDetector;
import com.nocta.satpamlobby.util.LobbyRenderer;
import com.nocta.satpamlobby.util.MediaStoreSaver;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LobbyFragment extends BaseFragment {

    private String currentMode = "solo";
    private int selectedLobbyNum = -1;
    private boolean usingCustomPhoto = false;
    private Bitmap customPhoto = null;
    private android.graphics.RectF customBar = null;
    private TextView galleryWarning;
    private Bitmap renderedResult = null;

    private LobbyRenderer renderer;
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String> pickImageLauncher;

    private RecyclerView lobbyGrid;
    private LinearLayout stepBackground, stepName, nameFieldsWrap, previewBox;
    private ImageView previewImage;
    private Button chipSolo, chipSquad4, chipSquad5;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickImageLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            checkCustomPhoto(uri);
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_lobby, container, false);
        renderer = new LobbyRenderer(requireContext());

        chipSolo = root.findViewById(R.id.chipSolo);
        chipSquad4 = root.findViewById(R.id.chipSquad4);
        chipSquad5 = root.findViewById(R.id.chipSquad5);
        lobbyGrid = root.findViewById(R.id.lobbyGrid);
        galleryWarning = root.findViewById(R.id.galleryWarning);
        stepBackground = root.findViewById(R.id.stepBackground);
        stepName = root.findViewById(R.id.stepName);
        nameFieldsWrap = root.findViewById(R.id.nameFieldsWrap);
        previewBox = root.findViewById(R.id.previewBox);
        previewImage = root.findViewById(R.id.previewImage);
        Button btnBack = root.findViewById(R.id.btnBackToGrid);
        Button btnGenerate = root.findViewById(R.id.btnGenerate);
        Button btnSave = root.findViewById(R.id.btnSaveLobby);
        root.findViewById(R.id.btnPickGallery).setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        lobbyGrid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        refreshGrid();

        chipSolo.setSelected(true); // state awal: mode Solo
        chipSolo.setOnClickListener(v -> switchMode("solo"));
        chipSquad4.setOnClickListener(v -> switchMode("squad4"));
        chipSquad5.setOnClickListener(v -> switchMode("squad5"));

        btnBack.setOnClickListener(v -> {
            stepName.setVisibility(View.GONE);
            stepBackground.setVisibility(View.VISIBLE);
        });

        btnGenerate.setOnClickListener(v -> doGenerate());
        btnSave.setOnClickListener(v -> doSave());

        return root;
    }

    private void switchMode(String mode) {
        currentMode = mode;
        usingCustomPhoto = false;
        customPhoto = null;
        customBar = null;
        galleryWarning.setVisibility(View.GONE);
        selectedLobbyNum = -1;
        chipSolo.setSelected(mode.equals("solo"));
        chipSquad4.setSelected(mode.equals("squad4"));
        chipSquad5.setSelected(mode.equals("squad5"));
        stepName.setVisibility(View.GONE);
        stepBackground.setVisibility(View.VISIBLE);
        previewBox.setVisibility(View.GONE);
        refreshGrid();
    }

    private int maxForMode(String mode) {
        if (mode.equals("squad4")) return LobbyRenderer.SQUAD4_LOBBY_COUNT;
        if (mode.equals("squad5")) return LobbyRenderer.SQUAD5_LOBBY_COUNT;
        return LobbyRenderer.LOBBY_COUNT;
    }

    private String assetPathFor(String mode, int num) {
        if (mode.equals("solo")) return "lobby/solo/" + num + ".jpg";
        return "lobby/" + mode + "/" + num + ".jpeg";
    }

    private void refreshGrid() {
        List<Integer> items = new ArrayList<>();
        int max = maxForMode(currentMode);
        for (int i = 1; i <= max; i++) items.add(i);
        lobbyGrid.setAdapter(new ThumbAdapter(items));
    }

    /** Cek foto dari galeri: kalau bar nickname terlihat langsung lanjut isi nama, kalau tidak -> peringatan. */
    private void checkCustomPhoto(Uri uri) {
        loading("Memeriksa tempat nickname...");
        bg.execute(() -> {
            try {
                Bitmap photo = decodeSampled(uri, 3416);
                IgnBarDetector.Result r = IgnBarDetector.detect(requireContext(), photo);
                mainHandler.post(() -> {
                    loadingOff();
                    if (r.found) {
                        customPhoto = photo;
                        customBar = r.bar;
                        usingCustomPhoto = true;
                        currentMode = "solo";
                        chipSolo.setSelected(true);
                        chipSquad4.setSelected(false);
                        chipSquad5.setSelected(false);
                        galleryWarning.setVisibility(View.GONE);
                        showNameStep();
                        ok("Tempat nickname terdeteksi, langsung isi namamu");
                    } else {
                        galleryWarning.setVisibility(View.VISIBLE);
                        err("Tempat nickname tidak terlihat di foto ini");
                    }
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal membaca foto: " + e.getMessage());
                });
            }
        });
    }

    private Bitmap decodeSampled(Uri uri, int maxSide) throws java.io.IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (java.io.InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / sample > maxSide * 1.5f) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        try (java.io.InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            Bitmap b = BitmapFactory.decodeStream(in, null, o2);
            if (b == null) throw new java.io.IOException("format foto tidak didukung");
            return b;
        }
    }

    private void showNameStep() {
        stepBackground.setVisibility(View.GONE);
        stepName.setVisibility(View.VISIBLE);
        previewBox.setVisibility(View.GONE);

        nameFieldsWrap.removeAllViews();
        int count = usingCustomPhoto ? 1 : (currentMode.equals("solo") ? 1 : (currentMode.equals("squad4") ? 4 : 5));
        for (int i = 0; i < count; i++) {
            EditText et = new EditText(requireContext());
            et.setHint("Nama Player " + (i + 1));
            et.setHintTextColor(getResources().getColor(R.color.text_muted));
            et.setTextColor(getResources().getColor(R.color.text_primary));
            et.setBackgroundResource(R.drawable.bg_input);
            et.setPadding(dp(16), dp(13), dp(16), dp(13));
            et.setTextSize(15f);
            et.setSingleLine(true);
            et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});
            if (!usingCustomPhoto && !currentMode.equals("solo")) et.setText("Player " + (i + 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            et.setLayoutParams(lp);
            nameFieldsWrap.addView(et);
        }
    }

    private void doGenerate() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < nameFieldsWrap.getChildCount(); i++) {
            names.add(((EditText) nameFieldsWrap.getChildAt(i)).getText().toString().trim());
        }

        loading("Membuat kartu lobby...");
        bg.execute(() -> {
            try {
                Bitmap result;
                if (usingCustomPhoto) {
                    result = renderer.renderCustomOnBar(customPhoto, customBar,
                            names.isEmpty() || names.get(0).isEmpty() ? "Player" : names.get(0));
                } else if (currentMode.equals("solo")) {
                    Bitmap bgBmp = BitmapFactory.decodeStream(
                            requireContext().getAssets().open(assetPathFor("solo", selectedLobbyNum)));
                    result = renderer.renderSolo(bgBmp, names.isEmpty() ? "Player" : names.get(0));
                } else {
                    Bitmap bgBmp = BitmapFactory.decodeStream(
                            requireContext().getAssets().open(assetPathFor(currentMode, selectedLobbyNum)));
                    result = renderer.renderSquad(bgBmp, currentMode, selectedLobbyNum,
                            names.toArray(new String[0]));
                }
                renderedResult = result;
                mainHandler.post(() -> {
                    previewImage.setImageBitmap(result);
                    previewBox.setVisibility(View.VISIBLE);
                    loadingOff();
                    ok("Kartu lobby berhasil dibuat");
                });
            } catch (Exception | OutOfMemoryError e) {
                mainHandler.post(() -> {
                    loadingOff();
                    err("Gagal membuat kartu: " + e.getMessage());
                });
            }
        });
    }

    private void doSave() {
        if (renderedResult == null) return;
        bg.execute(() -> {
            String filename = "nocta_lobby_" + currentMode + "_" + System.currentTimeMillis() + ".jpg";
            boolean ok = MediaStoreSaver.saveBitmap(requireContext(), renderedResult, filename,
                    Bitmap.CompressFormat.JPEG, 95);
            mainHandler.post(() -> {
                if (ok) ok("Kartu lobby tersimpan ke galeri");
                else err("Gagal menyimpan kartu lobby");
            });
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private class ThumbAdapter extends RecyclerView.Adapter<ThumbAdapter.VH> {
        private final List<Integer> items;

        ThumbAdapter(List<Integer> items) {
            this.items = items;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lobby_thumb, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            int num = items.get(position);

            holder.label.setText(String.valueOf(num));
            holder.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            holder.image.setPadding(0, 0, 0, 0);
            holder.image.setBackgroundResource(R.drawable.bg_card);
            Glide.with(holder.itemView)
                    .load(Uri.parse("file:///android_asset/" + assetPathFor(currentMode, num)))
                    .centerCrop()
                    .into(holder.image);

            boolean selected = !usingCustomPhoto && num == selectedLobbyNum;
            holder.overlay.setVisibility(selected ? View.VISIBLE : View.GONE);

            holder.itemView.setOnClickListener(v -> {
                selectedLobbyNum = num;
                usingCustomPhoto = false;
                customPhoto = null;
                customBar = null;
                galleryWarning.setVisibility(View.GONE);
                notifyDataSetChanged();
                showNameStep();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            ImageView image;
            View overlay;
            TextView label;

            VH(@NonNull View itemView) {
                super(itemView);
                image = itemView.findViewById(R.id.thumbImage);
                overlay = itemView.findViewById(R.id.thumbSelectedOverlay);
                label = itemView.findViewById(R.id.thumbLabel);
            }
        }
    }
}
